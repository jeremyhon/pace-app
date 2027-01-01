# Android update continuity

From Pace 0.2, the release application ID is `app.pace.training.mobile`. Keep it stable and increase versionCode on each release. The original 0.1 debug installation can coexist. Sync both apps and check history before removing the older one.

Release certificate SHA-256

`0E:EF:F2:23:02:EF:B9:7D:9F:5A:FC:1E:54:D8:49:A0:93:E9:0A:A4:13:04:04:75:55:9E:A1:A2:16:85:92:20`

Use the owner's existing private PKCS12 signing backup with alias pace. Never generate a replacement for updates. Keep the keystore, passphrase and all personal training data outside this repository. Verify the certificate fingerprint with apksigner before distributing a release. CI debug artifacts use a separate .debug ID and cannot update a release.
