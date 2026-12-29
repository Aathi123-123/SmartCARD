# Security reporting

Please use GitHub private vulnerability reporting if it is enabled under the repository’s Security tab. Otherwise contact the maintainer privately. Do not post personal card images, contact details, coordinates, secrets or detailed security findings in public issues.

Include the affected version, device model, Android version, expected behavior and a minimal example with fictional data. Use a disposable test installation.

## Maintainer checklist

- Review dependency updates, Android lint, automated tests and the merged manifest before publishing.
- Confirm the Gradle wrapper checksum against [Gradle's release checksums](https://gradle.org/release-checksums/) before changing it. Verify provenance and notices for each bundled OCR binary before updating the checksum list.
- Keep production signing keys, credentials, device data, exports, screenshots with user data and build outputs outside version control.
- Check lock and unlock, permission refusal, gallery return, deletion, offline behavior, notification privacy and exports on real devices. Keep private backups of signing keys and release mappings.
- The app lock is an additional UI control. It cannot protect an already compromised device or retract exported data.
