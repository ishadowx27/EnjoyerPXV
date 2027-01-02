# EnjoyerPXV changelog

Every change can be tuned in **Settings → EnjoyerPXV**.

## v3.0.0-beta

**Home learns your taste**
- **Your own taste profile:** the app works out what you like from all your likes, not from the last few posts you looked at. It compares your likes with what's on pixiv anyway, so a tag that's simply on everything doesn't count as a taste, and it knows which tags you like together.
- **It keeps learning** from what you like, save and open. On Home it also notices what you scroll past.
- **Pixiv's picks have to suit you too.** They're judged by your taste, and the ones that don't fit are dropped.
- **Varied:** no single tag or artist can fill a page, and about one post in ten is a surprise.
- **You decide how much:** tap **My taste** at the top of Home and move the slider between pixiv's picks and your taste.
- **No more repeats:** posts you've scrolled past on Home aren't shown again. Can be turned off.
- **Private:** the profile is a file on your phone and is never sent anywhere.

**This or That** (top of Home)
- Two pictures, tap the one you like more. It's the fastest way to teach the app, because it also learns what you like less. After each choice you see what it learned.

**Dice** (top of Home)
- One tap finds a post that should suit you, from any year since 2009.

**Also**
- Space and Timeless use your taste a little too.
- Settings → Home & Space has the slider and **Start learning again**. The old settings for mixing tags into Home are gone; the slider replaces them.

## v2.8.2-beta

**Any of them: use commas**
- **One rule for every search:** a comma means any of them, a space means all of them. `cat, dog` finds posts with either one; `girl cat, girl dog` finds girls with a cat or a dog.
- **Similar posts:** type `term1, term2, term3` to see posts that have at least one of them in their tags, title or description. Words added one by one still all have to match.
- **Search and the edit pencil:** with commas, titles and descriptions are searched too, and everything comes as one list in the right order without doubles. With "Whole tags only" it stays with the tags.
- **Selected tags:** select two or more tags on a post or under Most searched, and choose **All of them** or **Any of them**. The app remembers your choice.
- **Also in** novel and user results, and in the search of your downloads.

**Small things**
- The search button also uses what you've typed but not yet added as a tag.

## v2.8.1-beta

**Save to a server**
- **SMB, SFTP (SSH) and FTP:** pictures, GIFs, galleries and downloads can go straight to a folder on a NAS, a Windows PC, ZimaOS or any other server. Tap a save folder in Settings → Downloads or Permissions, then **Add a server**.
- **Browse and pick:** log in, walk through the server's folders, make a new one if you like, and tap **Save here**. The app writes a small test file first, so a folder that can't be written to is noticed right away.
- **Clear messages:** a wrong password, a server that's off or a full disk is said in plain words.
- **Safe:** passwords are encrypted with a key that never leaves the phone, an SSH server has to show the same key every time, and a picture only gets its name once all of it has arrived.
- On Android 17 and newer, the phone asks for permission to reach devices on your network. It's only asked when you use a server.

**Other file apps**
- If another app on the phone can pick folders, it's offered next to Android's own picker.

**Fixed**
- Picking another download folder now works right away instead of after a restart.
- A ZIP that couldn't be finished is removed, so it isn't taken for a complete one the next time.
- A download folder that stops working shows a message instead of closing the app.

## v2.8.0

**Similar posts: narrow it down**
- **Your own words:** type a word or tag at the top of Similar posts, and only posts that have it in their tags, title or description are shown. On a clown picture, add "male" to see only male clowns.
- **Works in Recent and Timeless.** Add several words to narrow it further; tap one to remove it.
- **English is fine:** the app also looks for the word's Japanese tags. Whole words only, so "male" doesn't bring up "female".

**Timeless: closer to the post**
- **Special tags count more:** a character or subject says more about a post than a tag that's on thousands of others. Before, sharing one common tag was enough.
- **Searches for tags together,** and uses the tags of the posts pixiv relates to it to see what the post is really about.
- **Only close matches** are shown, the closest first. It loosens up only when there are too few.

**From the 2.7 betas**
- **Speech bubbles rebuilt:** joined bubbles are separated, vertical text is read in the right order, and a different text color is a different speaker.
- **Two files per release:** 64-bit, and 32-bit for older devices.
- **Shorter licenses list,** with only what's in the app.

## v2.7.0-beta3

**Shorter licenses list** (Settings → About & licenses)
- Libraries whose code isn't in the app are gone from the list.
- What's left is one short line each: the name, which opens its page, and the license, which opens the license. Parts of the same project share one line.

Also has everything in 2.7.0 beta and beta 2 (see below).

## v2.7.0-beta2

Everything in 2.7.0 beta (see below), plus:

- **Fixed:** updating from inside the app could pick the 32-bit file on versions before 2.7.0. The files are now named so the 64-bit one always comes first.

## v2.7.0-beta

**Speech bubbles, rebuilt**
- **Reads like manga is written:** the app now finds the bubbles, columns and letters in the picture itself, and lays each speech out as a normal line before reading it. Text readers are made for horizontal text and often mixed up vertical columns, which garbled the translation.
- **Joined bubbles** are separated where their columns start at different heights, stand further apart, or the bubble's outline pinches in.
- **Text color:** lettering in a different color is a different speaker, even inside one bubble. Gemini AI is also told the colors, so it can use them (often black for men, pink for women) to choose "he" or "she".
- **Furigana** is left out even when it's squeezed between columns, and small bubbles that were missed are read too.
- Selecting text yourself works the same way.

**Similar posts: Timeless**
- **Related to the post:** it now searches by all of the post's telling tags, its title and its description, and ranks results by how alike they are. Before, it used only the first two tags and listed the oldest uploads first.
- **New posts get matches too:** when there's little to go by, the search widens step by step instead of coming back empty.
- Scrolling on goes back through the years, with the most popular matches of each.

**Two files per release**
- **64-bit** for any phone or tablet from about 2017 on, and **32-bit** for older ones. Both need Android 9 or newer. The in-app updater picks the right file by itself.

## v2.6.0-beta2

**Edit your search**
- **Pencil** at the top of the search results: change, add or delete the searched tags as text, then search again. Tapping the title does the same. "Whole tags only" can be turned off to also find longer tags containing your words. Back still returns to the post you came from.

**Faster**
- **Opening a picture full screen:** the picture from the post shows at once and sharpens when the full-size one arrives, instead of a blank screen. The next page's file is fetched ahead (not with Data saver on).
- **Opening a post:** it opens as soon as you tap. Before, up to 21 posts were saved one by one first. The preview you tapped is shown while the bigger picture loads.
- **Lists:** checking a page of posts against your block list no longer needs hundreds of database lookups, and ribbons and rating checks take far less work.
- **No more heavy logging:** every answer from pixiv was being written in full to a log file.
- **Text in pictures** is read once per picture, not again in full screen. It starts after the picture has settled, and drawings without text are skipped three times faster.
- **Starting up:** counting your most-liked tags and importing your mute list wait until the first screen is up.

**Lighter**
- The app is about 40% smaller, because it no longer carries a second copy of its parts for Intel devices. It now needs a 64-bit ARM phone or tablet, which covers practically every Android device made since 2017.

## v2.6.0-beta

**Speech bubbles**
- **Fixed: close bubbles mixed up.** Touching bubbles are often drawn as one white shape. Each speech is now told apart by its lettering (where its columns start and how far apart they stand), so it gets its own box and its own translation.
- **Missed bubbles:** small bubbles with only a word or two get a second, closer look.
- **Readable English:** an open box widens where there's room, instead of squeezing the English into a thin column.

**Comic rules**
- **Sounds and moans stay untranslated.** Moans, gasps and sound effects in Japanese, Korean and Chinese keep their original lettering and get no box. In a line that mixes both, only the speech is translated.
- **Watermarks are skipped:** no box over "don't repost" notices, account names and web addresses.
- **Punctuation** follows English comics: "...", "?!", with hearts and music notes kept.
- Both have a switch in Settings → Translation.

**Translation that follows the conversation**
- **Gemini AI** now gets all of a page's bubbles at once, with rules for manga, manhwa and manhua. It works out who is speaking, fills in missing subjects, and joins sentences that run across bubbles. This needs your own free key (Settings → Translation); without one, each bubble is still translated by itself.
- **Fixed:** the AI model used before was retired by Google on December 1. The app now picks a current free model by itself, and moves on to the next when one runs out for the day.

## v2.5.1

The finished 2.5 release: everything from the 2.5.0 betas, with saving back to holding a picture.

**Hold a preview for its menu**
- Holding a preview picture opens a menu: Open post, Open artist, Like / Remove like, Bookmark with tags (public or private), Block this post, Block this artist. Screen readers announce previews as "Open post" with "More options" for this menu.
- **Block posts:** a blocked post is hidden everywhere and never loaded again; manage them in Settings → Blocking & filters.

**Saving**
- **Hold a picture inside a post** (or in the full-screen view) to save its original, as before. The download button on pictures from the 2.5.0 betas is gone.

**Choose which ratings you see**
- Three color buttons at the top of every list of posts: green Safe, yellow Sexy, red R-18. Tap to hide or show those posts everywhere.

**Text in pictures**
- **Speech bubbles:** each bubble's text is read together as one sentence, columns right to left, without furigana.
- **Select text button** (dashed square) on each picture in a post and in the full-screen bottom bar: tap it, then drag a box around any text to read and translate it. Its corner is set in Settings → Translation.

**Translation**
- **New Settings → Translation:** choose Automatic, Google, Yandex, Lingva, MyMemory, DeepL or Gemini AI. DeepL and Gemini use a free API key of your own; with a key added, Automatic uses it first.

**Data saver**
- Smallest pictures in posts and small previews, to save mobile data and memory. The full-screen view and downloads stay original.

## v2.5.0-beta3

**Choose which ratings you see**
- Every list of posts now starts with three color buttons: green **Safe**, yellow **Sexy**, red **R-18**. Tap one to hide or show those posts. This covers Home, search, rankings, Liked, Following, similar posts, artists' pages, history, Space and People also liked.
- The choice applies everywhere at once and is remembered. At least one rating always stays on.

**Selecting text, fixed**
- **New Select text button** (a dashed square) on each picture in a post, next to its download button, and in the full-screen view's bottom bar. Tap it, then drag a box around the text; no holding needed, and the page doesn't scroll while you draw. When you let go, the text is read and translated in that box.
- Holding a picture and sliding still works too.

## v2.5.0-beta2

**Speech bubbles, read properly**
- **Bubble finder:** the reader now looks for speech bubbles, the white areas closed in by an outline, and keeps all the text of one bubble together as one sentence. Text outside bubbles is grouped by closeness, as before.
- **Manga order:** vertical columns are read right to left, each top to bottom.
- **No furigana:** the tiny reading hints printed beside kanji are left out, so they don't garble the sentence.
- **More room:** each bubble's box covers the bubble's inside, so the English has room to show.

**Draw your own box**
- Hold a picture in a post or the full-screen view until the phone buzzes, then slide your finger to draw a box around any text. When you let go, the text inside is read and translated, and the English appears in that box.
- Before the hold is recognized, tapping, scrolling and swiping work as usual.

**Download button instead of holding**
- Each picture in a post now has a **download button** that saves its original (GIF for ugoira). Pick its corner in **Settings → Downloads**: bottom right (default), bottom left, top right or top left.
- Holding a picture no longer saves it; holding now draws a box (see above).

**New Settings → Translation**
- **Translate with:** Automatic, Google, Yandex, Lingva, MyMemory, DeepL or Gemini AI. Your choice is tried first; if it fails or is busy, the others are tried in turn.
- **Gemini AI** and **DeepL** use a free API key of your own (from aistudio.google.com or deepl.com). With a key added, Automatic uses it first. Gemini handles manga dialogue and slang best.
- The text-in-pictures switches moved here, along with a switch for the phone's own translator.

## v2.5.0-beta

**Hold a preview for its menu**
- Holding a preview picture (Home, search, rankings, Liked, Space, People also liked) now opens a menu: **Open post**, **Open artist**, **Like** / **Remove like**, **Bookmark with tags** (public or private), **Block this post** and **Block this artist**.
- **Accessibility:** opening a post from the menu helps anyone who finds precise tapping hard, and screen readers (TalkBack) announce previews as "Open post" with "More options" for the menu.
- Holding a preview no longer saves it. **Hold to save** now works only on pictures inside a post and in the full-screen view.

**Block posts**
- **Block this post** hides it everywhere, right away, and it's never loaded again. **Block this artist** hides all of their posts.
- Blocked posts are listed in **Settings → Blocking & filters**, each with an Unblock button.

**Data saver**
- New switch in **Settings → Browsing & gallery**. Pictures inside posts load at pixiv's smallest full size (about 540 px instead of 1200 px or the original), and small square previews in Space and People also liked use pixiv's small squares. This saves mobile data and memory.
- The full-screen view and downloads still use the originals. With smaller pictures, text in pictures is harder to read automatically.

**Documentation**
- The README has a new "How to" section covering the hold menu, blocking, saving, Data saver and translating text in pictures.

## v2.4.0-beta2

**Text in pictures**
- **Fixed:** reading text in pictures failed with "Attempt to invoke virtual method … getClass() on a null object reference". The release build was stripping out parts of the built-in text reader; they're now kept. This also fixes the phone's own translator, which failed for the same reason.
- **Light yellow boxes:** every piece of text found in a post's pictures gets a see-through light yellow box. **Tap a box to translate it**; the English then covers that spot. Tap again to switch back to the original.
- **No button needed:** the translate button is gone from the full-screen view. Text is found by itself in the post (no need to open a picture), and in the full-screen view too.

## v2.4.0-beta

**Text in pictures, translated by itself**
- **Automatic:** pictures in a post (and in the full-screen view) are now read on their own as soon as they load. Every piece of Japanese, Korean or Chinese text found gets a box over it; no button needed. A small spinner shows while a picture is being read.
- **Tap a box** to see its English; tap again for the original. To have every box show the English right away, turn on "Show the English right away".
- **Manga-friendly:** tall pages and multi-panel strips are read in overlapping slices, so small lettering isn't lost. Vertical text in speech bubbles is gathered into one box per bubble and read in manga order (columns right to left, top to bottom).
- Each picture is read and translated once; going back to it shows the boxes instantly.
- Settings → Browsing & gallery: "Translate text in pictures by itself" (on by default) and "Show the English right away" (off by default).

## v2.3.0-beta3

- **Plain ribbons:** the corner ribbons no longer have words on them; the color alone tells you: green safe, yellow sexy, red R-18.
- **Play corner:** on animated posts, the ▶ mark moved from the top-right corner into the little top-left triangle above the rating ribbon, in blue, completing that corner.

## v2.3.0-beta2

**Ribbons instead of frames**
- **Rating ribbon:** preview pictures get a small ribbon across the top-left corner, like a "SOLD" ribbon: green **SAFE**, yellow **SEXY** (pixiv's "sensitive"), red **R-18**.
- **Play ribbon:** animated posts (ugoira) also get a blue ribbon with **▶** across the top-right corner.
- **Previews only:** ribbons show on preview pictures (Home, search, rankings, Space, People also liked), never on the pictures inside a post or in the full-screen view.
- **Options** in Settings → Look & layout: corner ribbon, colored frame or nothing; the play ribbon on or off; ribbon size; frame thickness.

## v2.3.0-beta

**Getting around**
- **Home button:** a little house at the top of every screen below Home, including posts, search, artists and the full-screen gallery. One tap takes you straight back to Home, however deep you are.

**Updates inside the app**
- **Update button** at the top of Home: checks for a new version right away.
- **Install from the app:** the update pop-up now has an **Install update** button. It downloads the new version with a progress bar and opens Android's installer: tap **Install**, then **Open**. No need to visit GitHub.
- The first time, Android asks you to allow EnjoyerPXV to install apps (one switch); after that it's just Install and Open.

**Settings, organized**
- Settings is now a short list of categories: Look & layout, Browsing & gallery, Home & Space, Downloads, Blocking & filters, History & lists, Novels, Account & connection, Permissions, Updates, About & licenses, and Advanced. Each opens its own screen.
- **New Permissions screen:** shows whether the app may install updates and which save folder it may use, with a button to change each.

**Your taste, not just your latest likes**
- **Most-liked tags:** Home and Space now lean towards the tags you've liked most across your whole Liked history (public and private), not only your latest likes. Recent likes, searches and opened posts are still mixed in.
- A new slider in Settings → Home & Space sets how strongly they lean (60% by default).

**Your pixiv mute list**
- Tags and users you muted on pixiv are added to the app's block list automatically, once a day. Nothing you blocked in the app is removed.
- Turn it off or import right away in Settings → Blocking & filters.

**Safety frames**
- Frames are twice as thick (10 px). The thickness slider now goes up to 20.

## v2.2.0-beta

**Translate text in pictures**
- **New:** a **Translate** button (文A) in the full-screen picture view. It finds Japanese, Korean or Chinese text in the picture, translates it into English, and puts a box over each piece of text.
- Boxes start see-through. **Tap a box** to cover it with the English, and tap again to see the original. Boxes follow you as you zoom and pan.
- Tap the Translate button again to hide or show all the boxes.
- The text reader is built into the app and reads the picture on your phone, so it doesn't depend on Google services. The text it finds is then translated online the same way as titles and comments. Because of the built-in reader, the app download is bigger.
- Works best on clean printed text. Handwriting, stylized lettering and text written vertically may be missed or read wrong.

## v2.1.0

The finished 2.1.0, with everything from the three betas plus:

**Translate**
- **Fixed:** "Couldn't translate: Google answered 429" (Google saying it's too busy). Translate now tries several services in turn (two Google addresses, Lingva and MyMemory), then the phone's own translator. A service that says it's busy is skipped for a few minutes. If everything fails, the message lists what each one said.

**Space**
- **Tap a tag's name** to open all of that tag's posts.
- **30 posts per row:** each row now holds up to 30 posts, mixing the tag's popular and newest works.

## v2.1.0-beta3

- **Removed:** the **Add tag** button from beta 2. It didn't work well, so it has been taken out. Everything else stays the same as beta 2.

## v2.1.0-beta2

**Downloads**
- **Fixed:** "Download gallery" (the folder option) saves every picture in the post, not just the first 3.
- **Faster and sturdier:** pictures download three at a time, and each one is retried if the connection hiccups. If some still fail, the message says how many, and tapping Download again fills in only the missing ones.

**Tags**
- **New: Add tag.** Under a post's tags, an **Add tag** button opens the post's pixiv page inside the app, where pixiv's tag editor lets you add tags. It only appears when the artist allows it; when the tags are locked, a note says so.

## v2.1.0-beta

**Downloads**
- **Whole gallery:** the Download button now saves every picture in the post, not just one.
- **Download pop-up:** for posts with several pictures, two big square buttons appear: purple **Download as ZIP** and dark blue **Download gallery** (a folder).
- **File names:** every file is named `postID_title_imageNumber` (for example `12345678_Sunset_1.png`). The ZIP and the folder are named `postID_title_imageCount`.
- Single pictures and ugoira (GIF) still save in one tap.

**Translate**
- **Fixed:** translating no longer fails with "Couldn't translate. Check your connection". It now uses Google Translate online, and falls back to translating on the phone. If both fail, the real reason is shown.
- **In place:** the translation replaces the original text. The new pill-shaped **Translate** button then reads **Show original** to switch back. Works for the title and description, comments and replies.

**Space**
- **Random picks:** each refresh shows 15 random tags in random order, taken from the tags of posts you like, open and search, however often you've seen them. Starred tags are always included.
- **Endless rows:** each row starts with at least 30 posts and loads more as you scroll sideways, so the app stays light.
- **Block means block:** blocking a tag hides its posts everywhere (Home, Space, rankings, People also liked, search), not even a thumbnail. All blocked tags are listed in Settings → EnjoyerPXV.

**Tags**
- **Hold a tag to favorite it:** it gets a ★ on every post that uses it and always appears in Space. Hold it again to unfavorite it. A tap still selects it for searching.

**Ranking**
- **Moved** to the far right of the bottom bar.
- **Uncensored:** Daily, Weekly, Men and Women now mix the all-ages and R-18 rankings in rank order. New **R-18 Daily, R-18 Weekly, R-18 Men** and **R-18 Women** tabs show only R-18. R-18 needs R-18 turned on in your pixiv account settings. Posts you already liked are left out.

**Safety frames**
- Every picture now has a slim colored frame instead of the R-18 badge: **green** safe, **orange-yellow** questionable, **red** R-18. R-18G posts are not shown anywhere. Frames can be turned off or made thicker in Settings → EnjoyerPXV.

**Look and layout**
- **Matte dark gray** is the new default theme, with a soft silver-gray accent. You can still change it in Settings → Appearance.
- **Left-handed layout:** an option in Settings → EnjoyerPXV puts Share, Like and Download on the left of the title and description.

**Updates**
- The update check now spots every new release by its name. Version numbers can go down (this is 2.1.0 beta after 3.1.0-1) and it still installs as an update.

## v3.1.0-1

Minor cosmetic update.
- **Home tab:** the first tab on the bottom bar, the one that opens when you start the app, is now called **Home** instead of "Recommended".

## v3.1.0

**New: Space tab**
- **Rows of posts by tag:** the new **Space** tab (last on the bottom bar) shows a row of posts for each tag on the posts you open. Tags you open more often rise to the top.
- **Star a tag:** keeps it at the top, and it shows more posts (30 instead of 10) on the next refresh.
- **Remove a tag:** takes it off Space for now. It can come back if you keep opening posts with it.
- **Block a tag:** never suggests it again. Blocked tags can be unblocked in Settings → EnjoyerPXV.
- **Refresh:** the button at the top loads a new set of posts. Posts you already liked are left out.
- **Adjustable:** the number of rows and posts per row can be changed in Settings → EnjoyerPXV.
- **Following tab:** the old "Space" tab (posts from artists you follow, plus the newest uploads) is now called **Following**.

**Search**
- **Most searched:** your 9 most-searched tags sit in a table at the top of search. Tap or hold them to select, then search them together with the round "Search by tag(s)" button.
- **Clear all:** a clearly labelled button erases your whole search history, after asking you first.

**Translate to English**
- **Translate links:** under a post's title and description, and under every comment and reply. Tap to see the English, tap again to hide it.
- **On your phone:** the translation runs on your phone (Google ML Kit). The first time a language is used, its pack (about 30 MB) is downloaded; after that it works offline. Nothing you translate is sent to a server.

**Old copy check**
- If an old copy of EnjoyerPXV (3.0.6 or earlier, which used a different app ID) is still installed, EnjoyerPXV now offers to remove it, so you can't open the old one by mistake.

**EnjoyerPXV, everywhere**
- **Own login guide:** the login help links now open EnjoyerPXV's own login guide.
- **Own About screen:** About shows the EnjoyerPXV logo and links.
- **Own welcome:** the welcome screen is EnjoyerPXV's own.
- **Saved novels:** saved novels name EnjoyerPXV as their publisher.

**Bug fixes**
- **Replies show their own text:** replies under a comment showed the parent comment's text instead of their own. They now show what the person actually replied.

## v3.0.8

- **Refresh in People also liked:** a Refresh tile now sits in the empty spot after the last picture (or on a new row if the last row is full). Tap it to clear the saved list and get a new random set, without closing the box.

## v3.0.7

**Gallery bugfix**
- **Opens filled:** tapping a picture now opens it already zoomed to fill the screen, the same view a double tap gave, starting at the top, so you can drag up, down and around to see all of it. You can switch this off in Settings → EnjoyerPXV.

**People also liked**
- **Stays open:** when you open a picture from "People also liked" and go back, the box is still open, at the same spot, with the same pictures.
- **New pictures on demand:** it only closes when you close it yourself, and closing it clears the list, so the next time you open it you get a fresh set.

**Traffic-light buttons**
- **Clear colors:** Share is red, Like is yellow and Download is green, in light and dark mode alike. Each color can be changed in Settings → EnjoyerPXV.

**Bug fix: Android's "Install anyway" warning**
- **The problem:** every EnjoyerPXV APK was signed with the original project's *public demo key*. Its password ("123456") was published in the code, and every copy of that project used the same key. Android checks who signed an app before installing it. A key that anyone can use can't be tied to a trusted developer, so Android showed its unknown-developer warning and asked you to install anyway.
- **The security risk:** anyone could have used that public key to build a fake "update" that Android would accept over EnjoyerPXV.
- **The fix:**
  - EnjoyerPXV is now signed with its own private key. The key is stored only in the project's encrypted GitHub secrets and is never in the code.
  - Every release is checked to be signed with that key before it is published.
  - The public demo key has been removed from the project.
- **New app ID:** the app now has its own permanent ID, `io.github.ishadowx27.enjoyerpxv`. It replaces the one borrowed from the original project, so it can be registered to EnjoyerPXV's developer with Google (Android developer verification).
- **One-time switch:** because the key and app ID changed, Android installs v3.0.7 as a new app. Install it, log in once, then uninstall the older EnjoyerPXV. Later updates install normally on top.

## v3.0.6

**Similar Posts**
- **New name:** "Similar Illust" is now **Similar Posts**.
- **Two modes, picked with buttons at the top:**
  - **Similar/Recent:** Pixiv's own related works, which lean towards recent uploads.
  - **Timeless:** works sharing the post's main tags from any year. The all-time most popular come first, then the rest from the oldest upload onwards.
- **No repeats:** works you already liked are left out of both modes.

**Gallery bugfixes**
- **Full-size pictures:** the gallery now opens the large original. It used to show a copy shrunk to screen size, which went blurry when zoomed.
- **More zoom:** you can zoom in up to 4× the full-size picture.

**Bug fixes**
- **Home keeps loading:** Home no longer stops loading when a whole batch is made of works you already liked.
- **No hidden files:** a work whose title starts with a dot no longer saves as a hidden file.

**Security fixes**
- **No plain HTTP:** the app only connects over secure HTTPS, except to your own phone (for local proxy tools).
- **Login kept out of backups:** your Pixiv login and settings are no longer copied into Android backups.
- **Crash screen locked:** other apps can no longer open EnjoyerPXV's crash screen or crash the app through it.
- **Safer release builds:** the tool that publishes releases is pinned to an exact, reviewed version, and normal builds get read-only access to the project.

## v3.0.5

- **Likes stick:** a like no longer disappears when you open another work and come back. The app updates its saved copy of the work as soon as you like it, and the heart always follows the newest information.
- **Liked tab stays current:** it reloads by itself whenever you like or unlike something.
- **Exact like counts:** a like is never counted twice.

## v3.0.4

- **No repeats of what you liked:** works you already liked no longer show up in Home or in "People also liked". They're all in the Liked tab.
- **Updates from EnjoyerPXV only:** the app checks this project's Releases for updates and downloads the APK from there.
- **Android only:** the project page, issue forms and builds now cover Android only.

## v2.0.3

- **People also liked:** once you like a work, a new box appears above its tags. Tap it to open up to 50 random works that people who liked it also liked; tap again to hide them.
- **Cleaner picture cards:** the download arrow on picture thumbnails is gone, since holding a picture saves it. The Download button below a work's pictures stays. The arrow can be turned back on in Settings → EnjoyerPXV.

## v2.0.2

- **New Liked tab:** your bookmarks are now a main tab, third on the bottom bar. The star button opens the bookmark filters.
- **Like, download and share cells:** tapping anywhere inside a cell activates it, not just the icon.
- **Views moved:** the view count now sits right under the title, followed by the description.
- **New Share cell:** takes the old views spot and shares the artwork's title, artist and link.
- **Gallery shows originals:** tapping a picture opens the gallery at full original resolution.
- **Releases:** each version is now published on GitHub with its notes and a direct APK download.

## v2.0.1

- **New name:** the app is called EnjoyerPXV everywhere, from installation to the About screen.
- **Stats box:** views, likes and download are stacked in a box of their own, with lines between them.
- **Tag table:** tags are laid out in a three-column table with visible lines.
- **Tag search:** tap or hold tags to select them (they turn light blue), then use the round "Search by tag(s)" button, which turns lime green.
- **Hide by tag:** "Hide works with these tags" now applies to the selected tags.
- **Find similar moved:** "Find similar illustrations" sits right below the pictures, above the artist.
- **Gallery:** tapping anywhere closes it; holding a picture saves it.
- **Settings → EnjoyerPXV:** sizes, colors, placement and on/off switches for every EnjoyerPXV feature.

## v2.0beta

- **Home feed:** mixes Pixiv's own recommendations with works for your most-searched terms, your recent bookmarks' tags and your bookmark tags.
- **Messages:** they disappear after 1 second.
- **App icon:** new icon.

## v1.8.8-enjoyer

- **One-tap saving:** a download arrow on every picture card saves the original upload in one tap.
- **Hold to save:** holding a card, a picture in the detail screen or a picture in the gallery saves it.
- **Original files:** originals keep their format (JPG or PNG), and ugoira are saved as GIF.
- **Save folder:** it is chosen once and remembered.
- **Back:** goes back through screens; on the first screen you press it twice to exit.
- **Separate install:** EnjoyerPXV installs alongside the official app.
