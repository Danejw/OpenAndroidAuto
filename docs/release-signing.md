# Signed releases

The regular CI workflow produces debug APKs for development. The **OpenAndroidAuto signed release** workflow produces signed modern and legacy release APKs, verifies both against the configured signing certificate, and publishes versioned APKs and checksums to GitHub Releases. It fails if any signing secret is missing or invalid.

## One-time signing setup

On your own computer, install a JDK (including keytool), Python 3 and the GitHub CLI. Sign in with `gh auth login` as Danejw. From this repository, run:

```sh
python tools/setup-release-signing.py --run
```

The helper creates or reuses a local password-protected PKCS#12 keystore under your home directory, confirms before adding secrets, and uses GitHub CLI to set the four existing signing secrets without printing their values. It will not replace an already configured key. The optional `--run` dispatches the release workflow on main after provisioning.

Keep an encrypted offline backup of the keystore and store the password separately in your password manager. Never commit the key or paste it into chat or issue trackers. Losing the signing key prevents installation of future updates over the signed app.

The repository secret names are `AARE_KEYSTORE_BASE64`, `AARE_KEYSTORE_PASSWORD`, `AARE_KEY_ALIAS` and `AARE_KEY_PASSWORD`. They are retained for compatibility with the existing Gradle signing configuration. If an existing signing key is already configured, use it without replacing it.

## Publishing an update

Set versionName and versionCode in `app/build.gradle.kts` using the existing version numbering convention. Push the change to main and run the [signed release workflow](https://github.com/Danejw/OpenAndroidAuto/actions/workflows/release.yml) on main, or push the matching version tag. The workflow will refuse to overwrite a published release or use a tag pointing at different source.

For modern Android phones, download the versioned APK without the legacy suffix from [GitHub Releases](https://github.com/Danejw/OpenAndroidAuto/releases). The first signed version may require uninstalling the previous debug or upstream package (the package ID is the same but the signer is different). Export app settings before uninstalling. Later updates signed with the same key can install over the previous release, with an increasing version code.
