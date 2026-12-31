# BizMaster Africa — Firebase & Codemagic Setup Guide

## 1. What Is Already Configured
- **Firebase Project**: `gen-lang-client-0150789656`
- **Cloud Firestore Named Database**: `ai-studio-android-bizmaste-11eb864f-ae71-4cc0-ab25-2831271b87aa` (configured in `app/src/main/res/values/firebase_applet_config.xml`)
- **Android Config**: `app/google-services.json` is already generated with package name `com.aistudio.bizmaster.africa` and the debug keystore SHA-1 fingerprint.
- **Security Rules**: `firestore.rules` enforces:
  - Google Sign-In authentication on all cloud data
  - Strict tenant isolation between businesses
  - **Branch-level permissions**: employees can only read, create, update, and delete products, sales, customers, and expenses inside their assigned `branchIds`; owners access all branches
  - All 6 roles: `Owner`, `Manager`, `Cashier`, `Accountant`, `Stock Controller`, `Viewer`
  - **Least-privilege update locks**: cashiers can only decrement product stock quantities (never increase); device `role` is pinned to the member's real server role; members cannot self-modify `role`, `status`, or `branchIds`; `branchId`, `createdAt`, and `recordedByUid` stay immutable after creation
  - Verified-email invite redemption (`pending_invites/{code}`) with locked lowercase email and assigned `branchIds`
  - Immediate blocking for revoked team members and revoked devices
  - Immutable `sales` and `audit_logs` records
- **Local Security Hardening**:
  - App PIN lock and per-employee PINs now use `PBKDF2WithHmacSHA256` (100,000 iterations, random per-record salt, constant-time comparison) with backward compatibility for legacy SHA-256 PINs.
  - Optional fiscal API endpoints require `https://` before encrypted credentials are stored.
- **Reliable Offline & Multi-Device Sync**:
  - Room database works offline; changes queue in `sync_outbox` with retry ordering that prevents stuck items from blocking newer records.
  - Bidirectional sync pushes pending creates/updates/deletes (including remote deletes for products, customers, and expenses) and pulls newer remote updates from other devices without overwriting unsynced local edits.
  - Full snapshot uploads are serialized with a mutex, check device revocation, and enforce assigned branch access.
- **Codemagic**: `codemagic.yaml` uses `instance_type: mac_mini_m2` (free tier compatible) and `java: 21` to build both debug and release APKs/AABs.

## 2. Authentication Note (Google Sign-In vs. Email/Password)
- This environment provisions **Google Sign-In via Android Credential Manager** (no anonymous auth, no hardcoded keys). Email/Password sign-in is **not** provisioned here, so the app uses verified Google accounts for both owners and invited employees rather than adding a fake local password screen.
- To add Firebase Email/Password sign-in after exporting to GitHub/Codemagic:
  1. Open **Firebase Console -> Authentication -> Sign-in method** and enable **Email/Password** (with email verification enforced so invites remain secure).
  2. Add Email/Password UI forms using `Firebase.auth.createUserWithEmailAndPassword` / `signInWithEmailAndPassword` and send verification emails (`sendEmailVerification()`) before redeeming invites.
  3. Keep `firestore.rules` unchanged—they already require `request.auth != null` and `request.auth.token.email_verified == true` for invite redemption.

## 3. Adding SHA-1 / SHA-256 for Release APKs & Codemagic
When building signed **release** APKs/AABs on Codemagic or for Google Play, register your release keystore fingerprints in Firebase Console so Google Sign-In continues working:
1. Get your upload keystore fingerprints:
   ```bash
   keytool -list -v -keystore my-upload-key.jks -alias upload
   ```
2. Open **Firebase Console -> Project Settings -> Your Android App (`com.aistudio.bizmaster.africa`)**.
3. Click **Add fingerprint** and paste both **SHA-1** and **SHA-256**.
4. Download the updated `google-services.json` and replace `app/google-services.json` (or base64-encode it into a Codemagic secret env var `GOOGLE_SERVICES_JSON_BASE64`).

## 4. Building an APK on Codemagic (Free Tier)
1. Push/sync this repository to GitHub (including `codemagic.yaml` at the root of the repo).
2. In Codemagic, open **BizMasterAfrica** -> **Check for configuration files** -> confirm `codemagic.yaml` is detected on `main`.
3. Choose workflow:
   - **`BizMaster Africa Debug APK`** (`bizmaster-android-debug`): builds a ready-to-install debug APK immediately with zero extra secrets required.
   - **`BizMaster Africa Release APK & AAB`** (`bizmaster-android-release`): add a Codemagic environment variable group with `STORE_PASSWORD`, `KEY_PASSWORD`, and base64-encoded `CM_KEYSTORE` (your upload keystore).
4. Optional: if you do not commit `app/google-services.json` to GitHub, store its base64 text as `GOOGLE_SERVICES_JSON_BASE64` in Codemagic Environment Variables; `codemagic.yaml` will restore it automatically before building.

## 5. Local Security Rules Testing
Run the included rules test suite against the single-database Firestore emulator:
```bash
npm install --no-save @firebase/rules-unit-testing firebase
firebase emulators:exec --only firestore --project demo-no-project "node --test firestore.test.js"
```

## 6. Remaining Manual Checks Before Production Launch
- Verify Google Sign-In on a physical Android phone after installing the APK built from Codemagic.
- If adding a second phone for remote monitoring, sign in with the Owner Google account (or invite an employee Gmail address with `Viewer`, `Manager`, or `Accountant` role from **More -> Cloud & Accounts -> Team & Roles**).
- Configure real verified statutory tax rates in **Branches** / **Tax Settings** (all countries default to `0%` until confirmed by the business owner).
- Optional fiscal authority API integration (e.g., MRA EIS, ZRA Smart Invoice, KRA eTIMS) is not live-connected unless you supply official API credentials.
