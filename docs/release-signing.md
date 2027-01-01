# Signing and publishing a release

Releases are built and signed on the maintainer's computer. The key is never
in the repository or on GitHub, and the GitHub build only checks that the
code passes its tests and still builds.

## The key

Android installs an update only when it has the same key as the installed
app, so keep the key file and its password backed up. To make one:

```bash
keytool -genkeypair -v -keystore iris-sms-release.jks -alias iris-sms \
  -keyalg RSA -keysize 4096 -validity 10000
```

Put its details in `keystore.properties` at the top of this repository. Git
ignores that file.

```properties
storeFile=C:/path/to/iris-sms-release.jks
keyAlias=iris-sms
storePassword=...
```

To use a file kept somewhere else, name it in `local.properties` instead:
`signing.properties=C:/path/to/keystore.properties`. The environment
variables `SIGNING_KEYSTORE_FILE`, `SIGNING_KEYSTORE_PASSWORD`,
`SIGNING_KEY_ALIAS` and `SIGNING_KEY_PASSWORD` win over both. Without any of
these, the release APK comes out unsigned.

## A release

1. Raise `versionCode` and `versionName` in `app/build.gradle.kts`.
2. Write what changed in
   `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt`, and add the
   version on top of the list in `release/ReleaseNotes.kt`. The app shows both
   under What's new.
3. If the database changed since the last release, it needs a new version and an
   `AutoMigration`. Never change a version a release already has: add it to
   `PUBLISHED` in `DatabaseMigrationTest`, and try the update on a phone.
4. Build with `./gradlew assembleRelease`, and check the signature with
   `apksigner verify --print-certs app/build/outputs/apk/release/IrisSMS.apk`.
5. Publish:

```bash
gh release create v1.0.0 app/build/outputs/apk/release/IrisSMS.apk \
  --title "Iris SMS 1.0.0" \
  --notes-file fastlane/metadata/android/en-US/changelogs/1.txt
```
