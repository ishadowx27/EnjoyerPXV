# Logging in to EnjoyerPXV

EnjoyerPXV offers two ways to log in.

## 1. Log in in the app (recommended)

1. On the login screen, choose **Log in with the in-app browser**.
2. Wait for Pixiv's login page to load.
3. Enter your Pixiv **username (or email) and password**, then tap **Login**.
4. When the success message appears, EnjoyerPXV opens the main page by itself after about 3 seconds.

**Having trouble?**
- **"Continue with Google" doesn't work:** Google blocks sign-ins inside apps. Use your Pixiv username and password instead (you can set a password in Pixiv's account settings).
- **The page stays white:** Pixiv may be blocked on your network. Turn on the connection bypass in the setup wizard, or use a VPN.

## 2. Log in with a token

Use this if you're already logged in on another Pixiv app and want to move your login over.

1. Choose **Log in with token**.
2. Paste your token, then confirm.
3. If it's valid, EnjoyerPXV opens the main page after about 3 seconds.

### Where to find a token

- **From EnjoyerPXV:** Settings → **Export login** copies your current token.
- **From another Pixiv app:** export its login/session data and look for the value named `refresh_token`. That value is your token.

**Important:** only paste a mobile login token (`refresh_token`). Never paste a web browser cookie (such as `PHPSESSID`). It won't work, and it would expose your account.
