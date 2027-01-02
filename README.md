<div align="center">

<img src="docs/icons/logo.png" width="128" alt="EnjoyerPXV logo"/>

# EnjoyerPXV

**A Pixiv client for Android, made for people who enjoy art.**

[![Latest release](https://img.shields.io/github/v/release/ishadowx27/EnjoyerPXV?label=latest&color=0096fa)](https://github.com/ishadowx27/EnjoyerPXV/releases/latest)
![Platform](https://img.shields.io/badge/platform-Android%209%2B-3ddc84)
[![License](https://img.shields.io/github/license/ishadowx27/EnjoyerPXV?color=ff9ec4)](LICENSE)

[**Download the latest APK**](https://github.com/ishadowx27/EnjoyerPXV/releases/latest) · [What's new](CHANGELOG.md) · [All versions](https://github.com/ishadowx27/EnjoyerPXV/releases)

<img src="docs/icons/enjoyer.jpg" width="360" alt="Enjoying art on EnjoyerPXV"/>

</div>

## Features

<table>
  <tr>
    <td width="96"><img src="docs/icons/home.png" width="72" alt=""/></td>
    <td><b>A Home feed that knows you</b><br/>Finds made for your long-term taste, mixed with pixiv's picks as far as they suit you. You set the mix with a slider. Works you already liked are left out.</td>
  </tr>
  <tr>
    <td><img src="docs/icons/download.png" width="72" alt=""/></td>
    <td><b>Save originals by holding a picture</b><br/>Inside a post or in the full-screen view, hold a picture to save its full-size original in its real format (JPG or PNG), ugoira as GIF, to a folder you choose once. The Download button saves a whole gallery as a ZIP or a folder.</td>
  </tr>
  <tr>
    <td><img src="docs/icons/liked.png" width="72" alt=""/></td>
    <td><b>Liked tab and "People also liked"</b><br/>Your bookmarks are one tap away on the bottom bar. Like a work to discover up to 50 works its fans also liked.</td>
  </tr>
  <tr>
    <td><img src="docs/icons/tags.png" width="72" alt=""/></td>
    <td><b>Search by several tags at once</b><br/>A work's tags sit in a clean table: select the ones you want and search them together.</td>
  </tr>
  <tr>
    <td><img src="docs/icons/home.png" width="72" alt=""/></td>
    <td><b>Space: your tags, your way</b><br/>Rows of posts for the tags on the posts you open. Star the ones you love, remove or block the rest.</td>
  </tr>
  <tr>
    <td><img src="docs/icons/search.png" width="72" alt=""/></td>
    <td><b>Smarter search and translation</b><br/>Your 9 most-searched tags one tap away, and one-tap English translations of titles, descriptions and comments, shown in place.</td>
  </tr>
  <tr>
    <td><img src="docs/icons/search.png" width="72" alt=""/></td>
    <td><b>Hold a preview for more</b><br/>Hold any preview picture to open the post, open the artist, like it, bookmark it with tags (public or private), or block the post or the artist.</td>
  </tr>
  <tr>
    <td><img src="docs/icons/search.png" width="72" alt=""/></td>
    <td><b>Data saver</b><br/>Loads the smallest pictures pixiv offers in posts and previews, to save mobile data and memory.</td>
  </tr>
  <tr>
    <td><img src="docs/icons/search.png" width="72" alt=""/></td>
    <td><b>Make it yours</b><br/>Settings is split into clear categories: look and layout, browsing, Home and Space, downloads, blocking, permissions, updates and more.</td>
  </tr>
</table>

## How to

**Hold a preview picture** (in Home, search, rankings, Liked, Space or "People also liked") to get its menu:

- **Open post** and **Open artist**. Opening from the menu also helps anyone who finds precise tapping hard; screen readers (TalkBack) offer the same menu as "More options".
- **Like** (or **Remove like**), and **Bookmark with tags**, where you pick tags and public or private.
- **Block this post**: it's hidden everywhere and never loaded again.
- **Block this artist**: all their posts are hidden everywhere.

Unblock posts, artists and tags in **Settings → Blocking & filters**.

**Save a picture from a post**: hold the picture (in the post or the full-screen view). It saves the original (GIF for ugoira). Holding a *preview* opens the menu above instead.

**Home learns your taste**: a taste profile, kept on your phone, works out what you like from all your likes, what you open and save, and **This or That** (two pictures, tap the one you like more). A slider on Home sets how much of it is your taste and how much is pixiv's picks. **Dice** finds one post that should suit you, from any year.

**Similar posts → Timeless**: posts about the same thing from any year. It works out what the post is about from its tags (special ones count more than common ones), title and description, shows only close matches with the closest first, then goes back year by year. It works for brand-new posts too.

**Similar posts → your own words**: type a word or tag at the top to see only posts that have it in their tags, title or description. On a clown picture, add "male" to see only male clowns. English words also find their Japanese tags, you can add several, and it works in both Recent and Timeless.

**Any of them**: in every search, a comma means any of them and a space means all of them. `cat, dog` finds posts with either one. When you select several tags, choose **All of them** or **Any of them**.

**Save to a server**: pictures can go straight to a folder on a NAS, a Windows PC, ZimaOS or any other server, over SMB, SFTP (SSH) or FTP. Tap a save folder in Settings → Downloads, then **Add a server**. Passwords are stored encrypted on the phone.

**Edit a search**: tap the pencil (or the title) at the top of the search results to change, add or delete tags, then search again.

**Data saver** (**Settings → Browsing & gallery**): pictures in posts load at pixiv's smallest full size (about 540 px) and small previews as small squares, using less mobile data and memory. The full-screen view and downloads still use the originals. Text in small pictures is harder to read, so the automatic translation of text in pictures may find less with Data saver on.

**Text in pictures**: Japanese, Korean and Chinese text in a post's pictures gets a light yellow box by itself. Speech bubbles are recognized as bubbles, so each bubble's text is translated as one sentence, read in manga order, without the tiny furigana reading hints. Tap a box to translate it, and tap again for the original.

- **Touching bubbles** are told apart by their lettering, even when they're drawn as one white shape, so each speech gets its own box.
- **Text color** counts too: black and pink lettering in the same bubble are two different speakers.
- **Sounds and moans stay as drawn**: effects like *pan pan* and moans like *an* or *ngu* get no box. Inside a sentence, only the speech is translated.
- **Watermarks** ("don't repost" notices, account names, web addresses) get no box.
- **Comic rules**: English comic punctuation ("...", "?!"), and an open box widens where there's room so the English is readable.
- Both switches are in **Settings → Translation**.

**Draw your own box**: tap the **Select text** button (the dashed square) on a picture in a post, or in the full-screen view's bottom bar, then drag a box around any text. When you let go, the text in the box is read and translated, and the English appears in that box. Choose the button's corner in **Settings → Translation**.

**Choose which ratings you see**: every list of posts (Home, search, rankings, Liked, Following, similar posts, artists, history, Space, People also liked) starts with three color buttons: green **Safe**, yellow **Sexy**, red **R-18**. Tap one to hide or show those posts everywhere; at least one stays on. Your choice is remembered.

**Translation services** (**Settings → Translation**): choose which service translates first: Automatic, Google, Yandex, Lingva, MyMemory, DeepL or Gemini AI. If it fails or is busy, the others are tried in turn. DeepL and Gemini need a free API key of your own:

- **Gemini AI** (best for comics): get a free key at aistudio.google.com → *Get API key*, then paste it into *Gemini AI API key*. It translates all of a page's bubbles together, so it follows who is talking to whom, supplies the "I" and "you" that Japanese, Korean and Chinese leave out, and keeps names and tone consistent. The other services translate each bubble by itself. When one Gemini model's free daily allowance runs out, the app moves on to the next.
- **DeepL**: sign up for *DeepL API Free* at deepl.com (500,000 characters a month), then paste the key into *DeepL API key*.

With a key added, *Automatic* uses it first. Keys are kept only on your phone.

## Install

1. Download the latest `EnjoyerPXV-…-64bit.apk` (any phone or tablet from about 2017 on) or, only if that won't install, `EnjoyerPXV-…-arm32bit.apk` from [Releases](https://github.com/ishadowx27/EnjoyerPXV/releases/latest).
2. Open it on your phone and allow installs from your browser or file manager if Android asks.
3. Log in with your Pixiv account.

R-18 works appear only when your Pixiv account allows them (pixiv.net → Settings → Viewing restrictions).

### Verify your download

Official EnjoyerPXV APKs (v3.0.7 and later) are signed with this certificate:

```
SHA-256: BE:B5:22:6E:27:DA:B8:83:B2:8C:1C:AF:DE:58:00:9C:57:B1:DE:6E:BF:FF:84:8F:57:2D:59:8C:BC:E8:09:75
```

An APK with any other signature did not come from this project.

Older versions stay available on the [Releases](https://github.com/ishadowx27/EnjoyerPXV/releases) page, each with its own notes.

## License

EnjoyerPXV is free software under the [GNU GPL v3.0](LICENSE). See [NOTICE](NOTICE) for copyright details.
EnjoyerPXV is not affiliated with pixiv Inc.
