# Sorting rules

Each file under [`rules/`](../rules/) teaches the app how to sort a kind of message and what
to read from it. `app/src/main/assets/default_rules.json` holds the same rules in one file;
`RulesUnionAssetTest` fails when the two differ, so change both and raise its `version`.

## Rule format

Each file is a document with a `version` and a list of `rules`:

```json
{
  "version": "1.0",
  "rules": [
    {
      "id": "hdfc-debit-01",
      "name": "HDFC Bank Debit Transaction",
      "priority": 100,
      "match": {
        "sender_pattern": "(?i)HDFCBK",
        "body_pattern": "debited[^\\n]{0,40}?INR\\s*([\\d,]+(?:\\.\\d{1,2})?)[^\\n]{0,40}?a/c\\s*[Xx*]*(\\d{4})",
        "body_must_contain": ["debited"],
        "guards_none": ["otp_mention"]
      },
      "action": {
        "category": "important",
        "sub_category": "transaction",
        "extract": {
          "amount": "$1",
          "account_last4": "$2",
          "type": "debit",
          "bank": "HDFC Bank"
        }
      },
      "contributed_by": "github_username",
      "created_at": "2026-07-27T00:00:00Z"
    },
    {
      "id": "generic-otp-01",
      "name": "Generic OTP Extraction",
      "priority": 50,
      "match": {
        "body_pattern": "(?i)(?:otp|code|password)\\s*(?:is|:)?\\s*(\\d{4,8})"
      },
      "action": {
        "category": "otp",
        "extract": {
          "otp_code": "$1"
        },
        "notification": "otp_popup"
      }
    }
  ]
}
```

### Field reference

| Field | Required | Meaning |
|---|---|---|
| `id` | yes | Unique, kebab-case, stable across releases (e.g. `sbi-credit-02`) |
| `name` | yes | Human-readable description |
| `priority` | yes | Higher wins when multiple rules match (built-in generic rules use ≤ 50) |
| `match.sender_pattern` | no | Regex matched against the normalized sender ID |
| `match.body_pattern` | no | Regex matched against the message body; capture groups feed `extract` |
| `match.body_must_contain` | no | All strings must be present, in any case |
| `match.body_must_not_contain` | no | None of these strings may be present, in any case |
| `match.word_starts` | no | `true` in rules made in the app: the words count only where a word starts, so `fee` finds `fees` and not `coffee` |
| `match.guards_none` | no | Named guards that must NOT match the body - the rule does not apply if any listed guard fires. Ids come from `rules/guards.json` or `rules/rule_guards.json` (e.g. `otp_mention`, `settled_payment`); a rule naming an unknown id is skipped with a logged warning |
| `match.regions` | no | Upper-case ISO 3166-1 alpha-2 codes of the countries the rule is written for (e.g. `["PK"]`). Left out, the rule runs for everyone. Set, it is skipped when the sender shows another country - see *Regional rules* below. |
| `match.groups` | no | In a user's rule: the groups the message was sorted into, as in `action.category`. A rule with groups acts through `action.then` and cannot sort |
| `action.category` | yes | `important` \| `promotional` \| `personal` \| `otp` \| `unknown` \| `spam`, or `keep` in a user's rule that does not sort |
| `action.sub_category` | no | e.g. `transaction`, `otp`, `bill`, `bank_alert`, `delivery`, `offer`, `scam`, `recharge`, `government`, `investment` |
| `action.extract` | no | Map of extracted keys to `$n` capture-group references or literals (`amount`, `account_last4`, `type`, `bank`, `otp_code`, `due_date`, `merchant`, …) |
| `action.extract_types` | no | Explicit types for extract keys where inference is wrong (see below) |
| `action.notification` | no | Kept for older files; the app does not use it |
| `action.then` | no | What else a user's rule does (see *What a user's rule can do*) |
| `contributed_by` | no | Who wrote the rule |
| `created_at` | no | ISO-8601 timestamp |

`spam` is the category for junk the rules recognise (prize bait, phishing);
it is a sorting decision. The `scam` **sub-category** is the fraud flag:
it drives the warning treatment (security notification, link confirmation)
and may sit on any category - a phishing SMS is `spam` + `scam`, while a
suspicious message impersonating a bank you actually use can stay
`important` + `scam` so the warning shows without hiding it. Neither can
hide a verification code or a money movement: the app lifts an OTP or an
extracted transaction out of `spam` exactly as it does out of `promotional`.

Keys are **snake_case**, exactly as shown.

### What a user's rule can do

Rules made in the app can do more than sort. `action.then` holds it; the app ignores it in
the bundled rules.

```json
"action": {
  "category": "keep",
  "then": { "add_to_due": true, "due_title": "Yoga class", "notify": "always" }
}
```

| Field | Meaning |
|---|---|
| `add_to_due` | Puts the day the message names into Due, with its time and amount. A message that names no day adds nothing, and a rule that names only a sender leaves that sender's offers and spam out |
| `due_title` | The title in Due; left out, it comes from the message |
| `notify` | `always` or `never`. Codes and scam warnings always notify |
| `star`, `mark_read`, `archive` | For messages that arrive after the rule. Codes and scam warnings are never marked read or archived |
| `delete_after_days` | Deletes messages that came after the rule, once they are this old. Starred ones stay |
| `delete_from` | When the user asked for that, in milliseconds. An import sets it to the time of the import |
| `spend_category` | What its payment counts as in Money, e.g. `FOOD` |
| `not_counted` | Its payment is left out of Money; the account's balance is still read |

The first matching rule decides the group, but **every** matching rule does what its `then`
says. Where two disagree, the one with the higher priority wins.

A rule without a `sub_category` only says where a message goes: what the message contains,
such as a payment, still comes from the bundled rules.

### Regional rules

A rule with `match.regions` is skipped when the **sender** shows another country: an Indian
DLT header (`VM-HDFCBK-S`) is India, and an international number is its calling code's
country when that code names exactly one. A sender that shows nothing runs every rule, and
a `spam` or `scam` rule is never skipped. No bundled rule sets `regions`.

### Typed extracts

Every extracted value is resolved to a **typed** value exactly once by the
app, so the rule only has to say *which capture is what kind of thing* - the
parsing itself (the amount grammar, date formats, merchant cleanup) is done
by the app.

The type is **inferred from the extract key**, so the terse form above needs
no annotations:

| Extract key | Inferred type |
|---|---|
| `amount`, `balance`, `available_limit`, `total_due`, `min_due`, `total_limit` | `amount` - a written figure read under the message's currency convention: `1,23,456.78` (INR), `1.000` = one thousand for CLP, `1.000,50` for EUR. The currency comes from the marker in the message (`Rs`/`INR`/`₹`, an ISO code, `$`, `€`...), else the SIM/locale or the Settings override - see `AmountParser` / `CurrencyDetector` |
| `due_date` | `date` - `DD-MM-YY(YY)`, `DD-MMM-YY(YY)` or `YYYY-MM-DD` |
| `merchant` | `merchant` - cleaned of reference digits and trailing month/year noise; a capture that is exactly a payee UPI handle (`9123456789@ybl`, `gpay-1234567890@okaxis`) is kept verbatim, digits included, after a masked reference in front (`XXXX6894-`) is stripped. These are not treated as a handle and fall through to the generic cleanup, which drops them when they start with a digit or hold a run of 5+ digits: a 12+ digit run followed by a separator (`519876543210-...`), a long hex mandate number, an account handle (`...@<ifsc>.ifsc.npci`), a rail code followed by digits (`UPI-9123...@ybl`), and a dotted label that holds a digit or is a narration word (`...@ybl.Ref5123`, `...@ybl.RRN`) |
| `type` | `transaction_type` - `debit` or `credit` |
| anything else | `text` - kept verbatim |

Where inference would be wrong, declare the type explicitly in
`action.extract_types` (values: `amount`, `date`, `merchant`,
`transaction_type`, `text`):

```json
"action": {
  "category": "important",
  "extract": { "renewal_date": "$1" },
  "extract_types": { "renewal_date": "date" }
}
```

A capture that fails to parse as its type is kept as raw text (the rule
still applies); a rule declaring an unknown type name is skipped entirely,
with a logged warning.

## Rule guidelines

- **Redact personal data.** Never include real phone numbers, full account numbers,
  names, or balances in rules or tests.
- **Be specific.** Prefer `sender_pattern` + `body_must_contain` over broad body regexes
  to avoid false positives.
- **One institution per file.** Add related rules (debit, credit, balance) to the same
  file, each with a unique `id`.
- **Test your regex.** Verify against your sample messages before submitting.
- **Write patterns that cannot hang the app.** Rule patterns run against every
  incoming SMS, and shape matters more than length: a pattern wrapped in `.*`
  once took **423 seconds** on a single long message here. Patterns are validated
  at load and rejected (with a logged warning) if they break these rules:
  - no leading/trailing `.*` or `[\s\S]*` - the engine already searches anywhere
    in the body, so a wrapper adds nothing and is what caused that bug;
  - no nested unbounded quantifiers (`(\d+)*`, `(\s*\w*)+`);
  - bound the gaps between anchors: `[^\n]{0,40}?`, not `.*`;
  - no variable-length lookbehind; `(?i)` is the only inline flag.
- **Prefer `guards_none` over hand-rolled exclusions.** `guards_none: ["otp_mention"]`
  beats `body_must_not_contain: ["OTP","otp"]` - the guard is maintained centrally.

## Sender ID database

Sender IDs (`HDFCBK`, `AMZNIN`, …) live in
`rules/sender_ids/india_sender_ids.json.gz`. Edit the JSON, then rebuild the bundled
SQLite asset:

```bash
python3 scripts/build_sender_db.py \
  rules/sender_ids/india_sender_ids.json.gz \
  app/src/main/assets/sender_ids.db
```

Commit both the JSON and the regenerated `.db`. For one wrong entry, add the right one to
`rules/sender_ids/corrections.json` and copy it to `app/src/main/assets/sender_id_corrections.json`:
corrections win over the directory.

The directory files nearly every sender under offers, schools and clinics too. So for a sender
it calls promotional, a message goes to Offers only when its header ends in `-P`, it comes from
a bare short code, or it reads like an advert: the `advert` guard in `rules/guards.json`.
Anything else goes to Updates.

## Parser lookup tables

Beyond the message rules, the parsers consult small community-editable lookup
tables under [`rules/tables/`](../rules/tables/). Each master file is mirrored at
`app/src/main/assets/tables/` (a unit test keeps the two identical - edit the
`rules/tables/` master and copy it over):

| File | Feeds | Contents |
| --- | --- | --- |
| `merchant_categories.json` | spend categories in Money | merchant-keyword regex → category (`FOOD`, `SHOPPING`, …), first match wins |
| `couriers.json` | delivery alerts | courier/merchant name keys (substring-matched against sender ids and bodies) and brand registered domains (matched against URL hostnames only) |
| `billers.json` | reminder type classification | known biller sender ids (literals, regex-escaped by the app), insurer name patterns, and bill-domain word patterns |
| `reminder_evidence.json` | reminder type classification | per-type scored evidence rows: `pattern` (body regex), `table_ref`/`sender_table_ref` (reuse of the `billers.json` regexes), `score`, optional `not_if_guard` (a guard id whose match suppresses the row) and `only_if_no_other_evidence`; `support` rows corroborate but can never classify alone. The threshold, tie-break order and bill-disqualifies-subscription arbitration stay in Kotlin - see the file's inline description |

The app assembles any regexes from these tables in code, so keep entries
simple: literal ids where the field says literal, and for pattern fields flat
case-insensitive fragments with word boundaries - never nested quantifiers,
never unbounded `.*` spans. Only public brand, courier, insurer, and biller
names belong here; scoring, thresholds and arbitration stay in Kotlin.

The brand identity table (`rules/brands/brands.json`, copied to `app/src/main/assets/`) also
carries the financial-institution data used to name accounts: entries with an
`is_issuer` field are institutions, and the optional `issuer_name`,
`issuer_senders`, and `issuer_aliases` fields override the brand's display
values where the account-naming view differs from the avatar view (for
example, SBI Card messages belong to the State Bank of India account while
keeping their own avatar). `is_issuer: true` means the entry can own an
account or card (banks, wallets, provident funds); `false` marks brands that
appear in money messages only as merchants or payment channels.

## Guard library

The parsers also consult a library of named **guards** - negative knowledge
like "this phrasing means a *failed* payment" or "this is a statement notice,
not a debit" - whose patterns live in [`rules/guards.json`](../rules/guards.json)
(mirrored at `app/src/main/assets/guards/guards.json`; a unit test keeps the
two identical - edit the `rules/` master and copy it over). Each entry:

```json
{
  "id": "failed_payment",
  "description": "Failed / declined payments - never a transaction.",
  "patterns": ["(?i)\\bhas\\s+failed\\b", "(?i)\\bunsuccessful\\b"]
}
```

- `id` - stable identifier; the app binds each id to a fixed semantic
  (scrub / reject / suppress) in code. Adding a new id has no effect until
  code consults it, and removing one only disables that veto.
- `patterns` - standalone regexes; the guard fires when ANY pattern matches.
  Prefix `(?i)` for case-insensitivity.

Because guards run against every incoming message, patterns are validated at
load and unsafe ones are skipped (with a logged warning): keep each pattern
under 512 characters, never start or end it with `.*`/`[\s\S]*`, never nest
unbounded quantifiers (`(a+)+`), never use a variable-length lookbehind.
Bounded spans like `[^\n]{0,80}?` are the right way to bridge words.

What a guard *means* - where it is consulted and what happens when it fires -
stays in Kotlin. Editing `guards.json` can fix a false positive (a new
statement phrasing leaking into transactions) but cannot change semantics.

### Referencing guards from rules: `guards_none`

A categorization rule can veto itself against named guards instead of
restating the patterns:

```json
"match": {
  "sender_pattern": "HDFCBK",
  "body_pattern": "(?i)debited[\\s\\S]{0,40}?Rs\\.?\\s*([\\d,]+)",
  "guards_none": ["otp_mention"]
}
```

means "this rule does not apply if any listed guard matches the body". Rules
may reference every `guards.json` id, plus the entries of
[`rules/rule_guards.json`](../rules/rule_guards.json) (mirrored at
`app/src/main/assets/guards/rule_guards.json`; a unit test keeps the two
identical) - guards that exist purely for rules, like `otp_mention`, which no
Kotlin call site consults. That file's id namespace is open: adding a guard
there needs no code change, so shared negative knowledge lives in one
editable entry instead of being copy-pasted across a hundred rules. The same
pattern-safety rules as `guards.json` apply, and a rule naming an unknown
guard id is skipped with a logged warning - it never fires without its veto.

`scripts/audit_rule_coverage.py` replays `guards_none` faithfully, so
coverage audits reflect exactly what the app would do.
