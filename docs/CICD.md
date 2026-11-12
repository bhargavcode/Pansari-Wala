# CI/CD

GitHub Actions workflow: [`.github/workflows/ci-cd.yml`](../.github/workflows/ci-cd.yml)

## Job toggles

Edit [`.github/cicd.flags`](../.github/cicd.flags) then push (or re-run the workflow):

```
android_enabled = true
ios_enabled = false
web_enabled = true
server_enabled = true
```

`true` / `1` / `yes` runs that job. Anything else skips it (and its deploy). Keep `ios_enabled = false` until iOS CI is implemented.

## Trigger

- Push / merge to **`main`** (also accepts `master`)
- Manual **workflow_dispatch** (optional: deploy server, try iOS placeholder)

## What runs today

| Job | Output |
|---|---|
| **android** | Matrix of 3 parallel jobs (pos/user/delivery), each debug + release → artifact `android-apks-<flavor>`; release APK pushed to Firebase App Distribution in the same job |
| **web** | JS browser dist → artifact `web-js-dist`, then SCP to EC2 web root + `nginx reload` (skips if EC2 secrets missing) |
| **server** | Fat JAR `jansho-server-all.jar` → artifact `jansho-server-jar`, then SCP to EC2 + `systemctl restart` (skips if EC2 secrets missing) |

Release `lintVital` is skipped on CI (`CI` env var) to keep runs ≲5 min; run lint locally.
| **ios** | Placeholder only — runs only when dispatch `build_ios=true` (exits until implemented) |

## Your environment (Jansho)

| Setting | Value |
|---|---|
| EC2 host | `16.4.81.103` (Elastic IP) |
| EC2 user | `ec2-user` |
| Deploy path | `/opt/pansari` (live host; public URL is still `https://api.jansho.com`) |
| Service | `pansari-server` |
| API (release APKs) | `https://api.jansho.com` |
| Web (marketing + admin) | `https://jansho.com` |

Bootstrap on the instance (Amazon Linux):

```bash
sudo bash scripts/bootstrap-ec2.sh ec2-user
sudo nano /opt/jansho/env
sudo systemctl start jansho-server
```

## One-time GitHub secrets

Repo → **Settings → Secrets and variables → Actions**  
(`https://github.com/bhargavcode/Jansho-Wala/settings/secrets/actions`)

### Android (optional until you need signed release)

| Secret | Value |
|---|---|
| `API_BASE_URL` | `https://api.jansho.com` (debug + release; all platforms) |
| `ANDROID_KEYSTORE_BASE64` | `base64 -i your.keystore \| pbcopy` (macOS) |
| `ANDROID_KEYSTORE_PASSWORD` | keystore password |
| `ANDROID_KEY_ALIAS` | key alias |
| `ANDROID_KEY_PASSWORD` | key password |

Without keystore secrets, **release** builds are unsigned locally; CI requires `ANDROID_KEYSTORE_BASE64`.

### Signing behavior

| Build type | Keystore | API URL |
|---|---|---|
| **debug** | debug / Firebase-matching if jks present | `https://api.jansho.com` |
| **release** | `jansho.jks` (production) | `https://api.jansho.com` (`API_BASE_URL` secret/env override) |

CI keeps the **latest 5** artifact sets per type (`android-apks-*`, `web-js-dist-*`, `jansho-server-jar-*`); older runs are deleted automatically.

### Download builds after a successful run

1. Open [GitHub Actions](https://github.com/bhargavcode/Jansho-Wala/actions/workflows/ci-cd.yml)
2. Click the green **CI/CD** run for your commit
3. Scroll to **Artifacts** at the bottom of the run page
4. Download:
   - `android-apks-<run_id>` — all 6 APKs (pos/user/delivery × debug/release)
   - `web-js-dist-<run_id>` — web JS bundle
   - `jansho-server-jar-<run_id>` — server fat JAR

Direct path pattern: **Actions → CI/CD run → Artifacts → Download zip**

### EC2 deploy (required for auto-upload)

| Secret | Value |
|---|---|
| `EC2_HOST` | `16.4.81.103` |
| `EC2_USER` | `ec2-user` |
| `EC2_SSH_KEY` | Full private key PEM contents |
| `EC2_DEPLOY_PATH` | `/opt/pansari` |
| `EC2_SERVICE_NAME` | `pansari-server` (optional; this is the default) |
| `EC2_WEB_ROOT` | `/var/www/pansariwala` (optional; web static root) |

## One-time EC2 setup

1. Install **Java 17** (Temurin/Corretto).
2. Copy repo scripts to the instance (or clone), then:

```bash
sudo bash scripts/bootstrap-ec2.sh ec2-user
sudo nano /opt/jansho/env                  # fill JWT/Mongo/Razorpay
```

This installs `scripts/jansho-server.service`, creates `/opt/jansho/env`, and allows passwordless `systemctl restart` for the deploy user.

3. Open the instance security group: **TCP 22 from 0.0.0.0/0** so GitHub Actions can SSH (home-IP-only SSH causes `Connection timed out`). Also open **80/443** for nginx (and **8080** only until TLS is on).
4. After the first CI deploy (or manual `scp` of the JAR): `sudo systemctl start jansho-server`

## Local commands (same as CI)

```bash
# Android
./gradlew :androidApp:assemblePosDebug :androidApp:assemblePosRelease \
  :androidApp:assembleUserDebug :androidApp:assembleUserRelease \
  :androidApp:assembleDeliveryDebug :androidApp:assembleDeliveryRelease

# Web
./gradlew :webApp:jsBrowserDistribution

# Server fat JAR
./gradlew :server:shadowJar
# → server/build/libs/jansho-server-all.jar

# Manual deploy
EC2_HOST=... EC2_USER=... EC2_SSH_KEY_PATH=~/.ssh/key.pem \
  EC2_DEPLOY_PATH=/opt/jansho ./scripts/deploy-server.sh
```

Release API URL locally:

```bash
API_BASE_URL=https://api.example.com ./gradlew :androidApp:assembleUserRelease
```

## iOS (later)

Not auto-built. When ready:

1. Three Xcode schemes with `JanshoProduct` = `POS` / `USER` / `DELIVERY`
2. Signing secrets / Fastlane Match
3. Replace the `ios` job placeholder in `ci-cd.yml` with `xcodebuild` archive + IPA upload

## Notes

- Default branch is **`main`** (workflow also listens to `master`).
- Deploy uses atomic upload (`*.jar.tmp` then `mv`) then restart.
- Web dist auto-deploys to EC2 when `EC2_*` secrets are set. See [AWS-HOSTING.md](./AWS-HOSTING.md) for nginx + domain setup.
- Full secret list: see § One-time GitHub secrets above.
