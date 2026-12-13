# Releasing Cadence on GitHub & Setting Up Obtainium Auto-Updates

Android requires every update to an installed APK to be signed with the **exact same signing certificate**. Cadence's `.github/workflows/release.yml` is built to **refuse** to build without your permanent keystore secrets so your signing key never changes and Obtainium updates always install cleanly in place.

---

## Step 1: Generate Your Permanent Release Keystore (Once Only!)

Run this command on your computer (keep the generated `.jks` file backed up in a password manager — **never commit it to git**, `.gitignore` already blocks `*.jks`):

```bash
keytool -genkeypair -v \
  -keystore cadence-release.jks \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000 \
  -alias cadence
```

You will be prompted for:
- A **keystore password** (save this — you'll enter it as `KEYSTORE_PASSWORD`)
- A **key password** (press Enter to reuse the same password, or pick a separate one — you'll enter it as `KEY_PASSWORD`)
- Your name/organization details (anything you like)

---

## Step 2: Base64-Encode the Keystore File

Convert `cadence-release.jks` into a single-line base64 string for GitHub Actions Secrets:

- **Linux:**
  ```bash
  base64 -w 0 cadence-release.jks > cadence-release.b64
  cat cadence-release.b64
  ```
- **macOS:**
  ```bash
  base64 -i cadence-release.jks | tr -d '\n' > cadence-release.b64
  cat cadence-release.b64
  ```
- **Windows (PowerShell):**
  ```powershell
  [Convert]::ToBase64String([IO.File]::ReadAllBytes("cadence-release.jks")) | Set-Content -NoNewline cadence-release.b64
  Get-Content cadence-release.b64
  ```

Copy the entire base64 string, then delete the temporary `cadence-release.b64` file (keep `cadence-release.jks` safely backed up offline!).

---

## Step 3: Add the 4 GitHub Actions Repository Secrets

1. Create a new empty GitHub repository (for example, `https://github.com/ArgSliver/Cadence` — do **not** initialize with a README or license since Cadence already has them).
2. Open your repository → **Settings** → **Secrets and variables** → **Actions**.
3. Click **New repository secret** and add these **4 exact secrets**:

| Secret Name | Value |
|---|---|
| `KEYSTORE_BASE64` | The entire single-line base64 output from Step 2 |
| `KEYSTORE_PASSWORD` | The keystore password you chose in Step 1 |
| `KEY_ALIAS` | `cadence` (or whatever `-alias` you used in Step 1) |
| `KEY_PASSWORD` | The key password you chose in Step 1 |

4. Confirm GitHub Actions can publish Releases:
   - Go to **Settings** → **Actions** → **General** → **Workflow permissions**
   - Ensure **Read and write permissions** is selected (our workflow also declares `permissions: contents: write`).

---

## Step 4: Push Code & Trigger a Signed Release

From inside the unzipped `cadence-music-widget` directory:

```bash
git init -b main
git add -A
git commit -m "v1.0.0: Initial release of Cadence"
git remote add origin https://github.com/ArgSliver/Cadence.git
git push -u origin main
git tag -f v1.0.0
git push -f origin v1.0.0
```

When GitHub receives the `v*` tag:
1. `.github/workflows/release.yml` automatically sets `versionName` (`1.0.0`) and monotonic `versionCode` (`10000`) from the tag.
2. Decodes your permanent `KEYSTORE_BASE64` into runner temp storage, runs `./gradlew testReleaseUnitTest` and `./gradlew assembleRelease`, verifies the certificate with `apksigner`, and deletes the temp keystore.
3. Publishes a GitHub Release with `Cadence-v1.0.0.apk` and `SHA256SUMS.txt`.

> **Tip for future updates**: Bump the tag (e.g., `v1.0.1`, `v1.1.0`) so `versionCode` increases (`10001`, `10100`). Android requires `versionCode` to be >= the installed version for Obtainium to update in place.

---

## Step 5: Add to Obtainium for Auto-Updates

1. Open **Obtainium** on your Android phone.
2. Tap **Add App** (or tap the **Get it on Obtainium** badge in `README.md`).
3. Paste your GitHub repository URL: `https://github.com/ArgSliver/Cadence`
4. Leave source as **GitHub** (auto-detected).
5. Tap **Add** → **Install**!
