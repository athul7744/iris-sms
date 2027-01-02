<img src="docs/logo.svg" alt="" width="96" />

# Iris SMS

[![Android CI](https://github.com/athul7744/iris-sms/actions/workflows/android.yml/badge.svg)](https://github.com/athul7744/iris-sms/actions/workflows/android.yml)
[![Latest release](https://img.shields.io/github/v/release/athul7744/iris-sms?sort=semver)](https://github.com/athul7744/iris-sms/releases/latest)

**Iris SMS** is an open-source SMS app for Android that sorts your inbox for you. People,
updates and offers stay apart, bank messages become a money page, and bills, parcels and
trips land on a timeline. It all happens on your phone: your messages never leave it.

<p align="center">
  <img src="docs/screenshots/inbox.webp" width="30%" alt="The inbox: one row per sender, with amounts and dates beside them, and filters at the bottom">
  <img src="docs/screenshots/money.webp" width="30%" alt="Money: what December cost, each account and card, and where the money went">
  <img src="docs/screenshots/due.webp" width="30%" alt="Due: a parcel, a picnic, bills, an appointment and a bus on one timeline">
</p>

It is named after Iris, the Greek messenger goddess of the rainbow, and each tab has its own colour.

> Iris SMS is built on [Clear SMS](https://github.com/itsluminous/ClearSMS) by its contributors,
> used under the Apache License 2.0. It is a separate app with its own design and releases, and is
> not made or endorsed by the Clear SMS project.

## Download

Get the APK from the [latest release](https://github.com/athul7744/iris-sms/releases/latest) on
your phone and open it. It needs Android 6 or later.

## Screenshots

<p align="center">
  <img src="docs/screenshots/conversation.webp" width="30%" alt="A conversation about a trip to Svalbard, with two messages starred">
  <img src="docs/screenshots/starred.webp" width="30%" alt="Starred messages: the ones you kept, newest first">
  <img src="docs/screenshots/add-to-due.webp" width="30%" alt="Add to Due: a picnic message with its date, time and amount filled in">
</p>

<p align="center">
  <img src="docs/screenshots/message-menu.webp" width="30%" alt="The menu on a held message: copy, star, add to Due, forward, share, and Delete last">
  <img src="docs/screenshots/copy-part.webp" width="30%" alt="Copy part: the amounts, account, UPI ID and number in a bank message, each with a copy button">
</p>

<p align="center">
  <img src="docs/screenshots/rule-offer.webp" width="30%" alt="After a picnic is saved in Due, Iris offers to add the next ones like it too">
  <img src="docs/screenshots/rule-editor.webp" width="30%" alt="A new rule: messages from Dev that say Picnic go into Due">
  <img src="docs/screenshots/rules.webp" width="30%" alt="Rules: your own, each tagged with what it does, and what Iris does by itself">
</p>

<p align="center">
  <img src="docs/screenshots/account.webp" width="30%" alt="A bank account's balance and its payments, day by day">
  <img src="docs/screenshots/due-trips.webp" width="30%" alt="A bus, a train and a flight, each on its own ticket card">
</p>

<p align="center">
  <img src="docs/screenshots/light-inbox.webp" width="30%" alt="The inbox in light mode">
  <img src="docs/screenshots/light-money.webp" width="30%" alt="Money in light mode">
  <img src="docs/screenshots/light-due.webp" width="30%" alt="Due in light mode">
</p>

<p align="center">
  <img src="docs/screenshots/welcome.webp" width="22%" alt="The welcome page: Hi, welcome to Iris">
  <img src="docs/screenshots/welcome-people.webp" width="22%" alt="The tour: your people come first">
  <img src="docs/screenshots/welcome-money.webp" width="22%" alt="The tour: see where your money goes">
  <img src="docs/screenshots/welcome-due.webp" width="22%" alt="The tour: never miss a date">
</p>

## Features

- **Sorted inbox** - one row per sender, sorted into People, Updates, Offers and Spam by
  plain rules you can read and change (no ML black box).
- **MMS receive & send** - picture messages download automatically and send from the
  photo picker, camera or any file, compressed on-device to the carrier's size limit.
- **Dual SIM** - remembers the SIM for each recipient, shows which SIM will send, and
  tags every message with its SIM.
- **Scheduled and delayed sending** - long-press Send to schedule a message, or add a
  short delay with Cancel before it goes out. Both survive reboots.
- **Delivery status** - Sending, Sent, Delivered from real carrier reports, and Not sent
  with a retry. A failed picture message says why.
- **Organise conversations** - star a message to find it again, pin, archive and mute
  conversations, block senders or keywords, and recover deleted messages from a 30-day recycle bin.
- **Everything at your finger** - hold a message or a conversation and its actions open
  right there, grouped by what they do.
- **Copy part of a message** - one tap for a code, amount, reference, number or link, or select
  any words you like.
- **Search** - full-text search over messages, contacts and sender names, with category
  and time filters. A result opens the conversation at that message.
- **Money** - bank SMS become accounts, cards, a month's spending and a day-by-day statement
  in each message's own currency, with an optional cash wallet and account groups.
- **Due** - a timeline of bills, card due dates, trains, flights, buses, deliveries and
  appointments, each with its own card. A card bill closes by itself when the payment
  message arrives, and a parcel when it is delivered.
- **Reminders** - an hour before a trip or an appointment when the message gives the time,
  or at 9 in the morning the day before. Add any message to Due yourself, or correct what
  Iris read from it.
- **OTP handling** - big OTP notifications with Copy and Delete, optional auto-copy, and
  auto-delete after a day, a few days, a week, or one or three months. Starred codes stay.
- **Scam awareness** - heuristic flagging of likely scam/fraud messages.
- **App lock** - an optional lock on the whole app with your phone's screen lock,
  a hidden preview in recent apps, and optional hidden message text in notifications.
- **Shortcuts and sharing** - launcher shortcuts and Direct Share targets for pinned and
  recent conversations, and conversation notifications on Android 11+.
- **Backup & restore** - scheduled local backups of messages and settings to a folder
  you choose. Lock settings never go into a backup file.
- **Themes** - light, dark, and system, with a color for each section. Wallpaper
  colors are optional on Android 12+.
- **Your own rules** - pick a sender, words or a whole group, and Iris adds the date to Due,
  sorts, stars, archives, silences or deletes messages like it by itself. Ready-made rules
  delete old offers and spam.
- **Open rules** - the built-in rules are plain JSON, bundled with the app.

## Privacy Principles

- **Your messages stay on your phone.** No servers, no telemetry, no analytics.
  The app makes one request of its own: once a day it asks GitHub for the newest
  version number. It sends nothing about you, and you can turn it off in
  *Settings → Help and about*. MMS also uses the network: retrieving a picture message is a transaction
  the *Android system's* MMS service performs with your carrier's MMSC over
  the carrier network. That transaction is how the MMS protocol works, never
  leaves the carrier network, and involves no third party.
- **Minimal permissions, and no permission used behind your back.** The
  manifest asks for what a default SMS app needs, plus one opt-in: the
  phone-call permission behind *Settings → Conversations → Direct call*. Android
  offers no way to declare a permission conditionally, so it appears in the
  app's permission list for everyone - but it is requested only at the moment
  you switch Direct call on, and while the toggle is off (the default) every
  Call button opens the dialer prefilled, exactly as it would without the
  permission.
- **No proprietary dependencies.** No Firebase, no Play Services - pure AOSP compatible.
- **Your data stays on your device.** Backups are local files you control.
- **Transparent categorization.** Every rule is human-readable JSON you can inspect,
  edit and export.

## Building

Requirements, the CI check commands, and notes on the release APK (R8-shrunk,
not obfuscated) are in [docs/building.md](docs/building.md).

## Sorting rules

The rules are plain JSON under [`rules/`](rules/), bundled into the APK at build time.
[docs/rules.md](docs/rules.md) describes the format.

## Translations

Text with no translation shows in English.

<!-- translation-status:start -->
<!-- Generated by scripts/translation_status.py - do not edit by hand. -->
| Language | Code | Translated | Coverage |
| --- | --- | ---: | ---: |
| Hinglish | `b+hi+Latn` | 1001 / 1038 | 96% |
| German | `de` | 1003 / 1038 | 96% |
| Spanish | `es` | 1003 / 1038 | 96% |
| Hindi | `hi` | 1001 / 1038 | 96% |

Coverage counts strings the translation defines, out of 1038 translatable items in English (each plural counted once); it measures presence, not quality. Regenerate with `python3 scripts/translation_status.py`.
<!-- translation-status:end -->

## Design

The design system and every screen are in [docs/design](docs/design/index.html).

## License

Iris SMS is free software under the [GNU General Public License, version 3](LICENSE): you may use,
change and share it, and a version you share must stay under the same licence with its source code.

The parts that come from Clear SMS were released under the
[Apache License 2.0](LICENSES/Apache-2.0.txt), and keep its notices. [NOTICE](NOTICE) lists the
original project and the bundled artwork and fonts.
