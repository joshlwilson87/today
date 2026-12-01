# Permanent signing

Generate a dedicated key locally using Java 17 keytool. Never commit the key or passwords.

```sh
keytool -genkeypair -keystore today.p12 -storetype PKCS12 -alias today -keyalg RSA -keysize 3072 -validity 10000
```

Keep a private backup of the keystore and password. Encode the keystore locally as base64 (Linux: `base64 -w0 today.p12`; macOS: `base64 -i today.p12 | tr -d '\\n'`; PowerShell: `[Convert]::ToBase64String([IO.File]::ReadAllBytes((Resolve-Path today.p12)))`). Set GitHub Actions repository secrets TODAY_KEYSTORE_B64, TODAY_STORE_PASSWORD and TODAY_KEY_PASSWORD (same password for PKCS12). Do not paste credentials into chat or commit them. Run the experimental workflow first and verify its signing log. Uninstall temporary debug builds once before installing the permanently signed version, after exporting any reminders. Test a second permanently signed build as an in-place update before publishing an approved release.
