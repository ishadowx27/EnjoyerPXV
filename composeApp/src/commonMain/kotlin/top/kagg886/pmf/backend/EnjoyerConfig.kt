package top.kagg886.pmf.backend

import com.russhwolf.settings.Settings
import com.russhwolf.settings.boolean
import com.russhwolf.settings.int
import com.russhwolf.settings.long
import com.russhwolf.settings.string

/** Everything EnjoyerPXV adds on top of Pixiv-MultiPlatform that can be tuned from Settings > EnjoyerPXV. */
object EnjoyerConfig : Settings by SystemConfig.getConfig("enjoyer") {
    // Picture cards
    // Off since 2.0.3 (holding a picture saves it); can be turned back on in Settings.
    var cardSaveButton by boolean("card_save_button_v2", false)
    var cardSaveButtonSize by int("card_save_button_size", 32)
    var cardSaveButtonCorner by int("card_save_button_corner", CORNER_BOTTOM_START)
    var cardSaveButtonColor by long("card_save_button_color", 0L) // 0 = theme color
    var longPressSave by boolean("long_press_save", true)

    // Searching by several selected tags: any of them is enough instead of all.
    var tagSearchAny by boolean("tag_search_any", false)

    // 2.1.0 beta
    var matteThemeApplied by boolean("matte_theme_applied_v21", false)
    var leftHanded by boolean("left_handed", false)
    var favoriteTags by string("favorite_tags_v21", "")
    var safetyFrames by boolean("safety_frames", true)
    var safetyFrameWidth by int("safety_frame_width_v23", 10)

    // How previews show how explicit a post is: ribbon across the top-left corner (default), frame, or nothing.
    var ratingMarker by int("rating_marker", MARKER_RIBBON)
    var animatedRibbon by boolean("animated_ribbon", true)
    var ribbonSize by int("ribbon_size", 14)

    // Translate text in pictures by itself (in the post and in the full-screen view).
    var autoPictureText by boolean("auto_picture_text", true)
    var pictureTextOpen by boolean("picture_text_open", false)

    // 2.5.0 beta
    var dataSaver by boolean("data_saver", false)
    var blockedPosts by string("blocked_posts", "")

    // 2.5.0 beta 2: translation
    var translateService by string("translate_service", "auto")
    var deeplKey by string("deepl_key", "")
    var geminiKey by string("gemini_key", "")
    var geminiModel by string("gemini_model_v26", "auto")

    // Comics: moans and sound effects stay in the original, and watermarks get no box.
    var keepSounds by boolean("keep_sounds", true)
    var skipWatermarks by boolean("skip_watermarks", true)
    var usePhoneTranslator by boolean("use_phone_translator", true)

    // Download button on the pictures inside a post (replaces hold-to-save there).
    var postSaveButton by boolean("post_save_button", true)
    var postSaveButtonCorner by int("post_save_button_corner", CORNER_BOTTOM_END)

    // Which ratings lists show (the three color buttons above every list of posts).
    var showSafe by boolean("show_safe", true)
    var showSexy by boolean("show_sexy", true)
    var showR18 by boolean("show_r18", true)

    const val MARKER_NONE = 0
    const val MARKER_RIBBON = 1
    const val MARKER_FRAME = 2
    var spaceTagCount by int("space_tag_count", 15)

    // 2.3.0 beta
    var likedTagProfile by string("liked_tag_profile", "")
    var likedTagProfileTime by long("liked_tag_profile_time", 0L)
    var favorMostLiked by int("favor_most_liked", 60)
    var importPixivMutes by boolean("import_pixiv_mutes", true)
    var pixivMutesTime by long("pixiv_mutes_time", 0L)

    // Detail screen
    var statsBoxWidth by int("stats_box_width", 88)
    var statsIconSize by int("stats_icon_size", 28)
    var shareColor by long("share_color", TRAFFIC_RED)
    var likeColor by long("like_color", TRAFFIC_YELLOW)
    var downloadColor by long("download_color", TRAFFIC_GREEN)
    var tagColumns by int("tag_columns", 3)
    var tagSelectedColor by long("tag_selected_color", LIGHT_BLUE)
    var tagSearchButtonColor by long("tag_search_button_color", LIME_GREEN)
    var tagSearchButtonHeight by int("tag_search_button_height", 52)
    var similarAboveAuthor by boolean("similar_above_author", true)

    // Gallery
    var galleryTapToClose by boolean("gallery_tap_to_close", true)
    var galleryOpenFilled by boolean("gallery_open_filled", true)

    // Messages and navigation
    var messageMillis by int("message_millis", 1000)
    var exitConfirm by boolean("exit_confirm", true)

    // Space tab
    var spaceData by string("space_data", "")
    var spaceSections by int("space_sections", 10)
    var spaceItems by int("space_items", 10)
    var spaceStarredItems by int("space_starred_items", 30)

    // Home feed
    // 0: only pixiv's picks, 100: only your taste (util/taste.kt).
    var homeTasteShare by int("home_taste_share", 70)
    var homeSkipSeen by boolean("home_skip_seen", true)

    const val CORNER_BOTTOM_START = 0
    const val CORNER_BOTTOM_END = 1
    const val CORNER_TOP_START = 2
    const val CORNER_TOP_END = 3

    const val LIGHT_BLUE = 0xFFADD8E6
    const val LIME_GREEN = 0xFF32CD32
    const val TRAFFIC_RED = 0xFFE53935
    const val TRAFFIC_YELLOW = 0xFFFDD835
    const val TRAFFIC_GREEN = 0xFF43A047
}
