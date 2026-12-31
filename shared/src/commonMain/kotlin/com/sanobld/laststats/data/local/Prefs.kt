package com.sanobld.laststats.data.local

/** Core and appearance settings. Service-specific keys live next to their service. */
object Prefs {
    // ── Account / data source ────────────────────────────────────────────────
    val username = StringPref("ls_username")
    val apiKey = StringPref("ls_apikey")
    val lbUsername = StringPref("ls_lb_username")
    val lbToken = StringPref("ls_lb_token")
    val source = StringPref("ls_source")            // 'lfm' | 'lb' | 'sono' | 'teal'
    val sonoUsername = StringPref("ls_sono_username")
    val sonoToken = StringPref("ls_sono_token")
    /** teal.fm: handle, its permanent AT Protocol id and the server that holds its records. */
    val tealHandle = StringPref("ls_teal_handle")
    val tealDid = StringPref("ls_teal_did")
    val tealPds = StringPref("ls_teal_pds")
    val cacheSource = StringPref("ls_cache_source")
    val merge = BoolPref("ls_merge", false)
    val mergeLfmUser = StringPref("ls_merge_lfm_user")

    /** The person's own Last.fm API key for the second account (empty: the built-in one). */
    val mergeLfmKey = StringPref("ls_merge_lfm_key")
    val mergePending = IntPref("ls_merge_pending", 0)
    /** Order of the sources when two of them have the same play, first wins: "lfm,lb,sono,teal,sp" (empty: main, others, imports). */
    val priority = StringPref("ls_priority")
    val cacheOwner = StringPref("ls_cache_owner")
    val sessionOnly = BoolPref("ls_session_only", false) // "remember me" was off: sign out at next launch
    val secretKey = StringPref("ls_secret_key")
    val sessionKey = StringPref("ls_session_key")
    val displayName = StringPref("ls_display_name")
    val accounts = StringPref("ls_accounts")        // JSON
    val activeAccount = IntPref("ls_active_account", 0)
    val comparisonsCount = IntPref("ls_comparisons_count", 0)

    // ── Appearance ───────────────────────────────────────────────────────────
    val theme = StringPref("ls_theme", "system")    // system | light | dark
    val themeStyle = StringPref("ls_theme_style", "default")
    val accent = StringPref("ls_accent", "purple")  // named key or #RRGGBB
    val accentDark = StringPref("ls_accent_dark")
    val useDayNightAccent = BoolPref("ls_use_daynight_accent", false)
    val dayNightUseHours = BoolPref("ls_daynight_use_hours", false)
    val dayStartHour = IntPref("ls_daynight_day_start_hour", 7)
    val nightStartHour = IntPref("ls_daynight_night_start_hour", 20)
    val useDynamicColor = BoolPref("ls_use_dynamic_color", false)
    val useNowPlayingColor = BoolPref("ls_use_nowplaying_color", false)
    val nowPlayingFallbackColor = StringPref("ls_nowplaying_fallback_color")
    val lastArtworkColor = StringPref("ls_last_artwork_color")
    val artworkColorTheme = BoolPref("ls_artwork_color_theme", false)
    val keepLastArtworkColor = BoolPref("ls_keep_last_artwork_color", false)
    val oledMode = BoolPref("ls_oled_mode", false)
    val colorHarmony = StringPref("ls_color_harmony", "mono") // a key of ColorHarmonyKeys (ui/theme/Color.kt)
    val locale = StringPref("ls_locale", "fr")
    val textScale = DoublePref("ls_text_scale", 1.0)
    val appFont = StringPref("ls_app_font", "GoogleSansFlex")
    val customFontB64 = StringPref("ls_custom_font_b64")
    val customFontName = StringPref("ls_custom_font_name")
    val imageShape = StringPref("ls_image_shape", "mix") // mix | square | circle | shape:N
    val navLabels = BoolPref("ls_nav_labels", true)
    /** Floating tab bar (Material 3 Expressive toolbar) instead of the classic navigation bar. */
    val navFloating = BoolPref("ls_nav_floating", false)
    /** Tab bar style (NavStyle): classic | floating | glued | docked | pill | minimal. Empty = from navFloating. */
    val navStyle = StringPref("ls_nav_style", "")
    val navLayout = StringPref("ls_pc_mode", "auto")     // auto | on (side rail) | off (bottom bar)
    val railCollapsed = BoolPref("ls_rail_collapsed", false)
    val hapticFeedback = BoolPref("ls_haptic_feedback", true)
    val motionBlur = BoolPref("ls_motion_blur", true)
    val livingArtwork = BoolPref("ls_living_artwork", true)
    val startupTab = IntPref("ls_startup_tab", 0)

    // ── Animated covers ──────────────────────────────────────────────────────
    val motionArtwork = BoolPref("ls_motion_artwork", true)
    val artistLogos = BoolPref("ls_artist_logos", true)
    /** Lyrics that follow a 30 s preview. */
    val previewLyrics = BoolPref("ls_preview_lyrics", true)
    val shareArtistStyle = BoolPref("ls_share_artist_style", true)
    val dashMotion = BoolPref("ls_dash_motion", true)
    val motionAlbums = BoolPref("ls_motion_albums", true)
    val motionArtists = BoolPref("ls_motion_artists", true)
    val motionTracks = BoolPref("ls_motion_tracks", true)
    val motionQuality = StringPref("ls_motion_quality", "auto")
    val motionSource = StringPref("ls_motion_source", "auto")
    val motionOrder = StringPref("ls_motion_order")
    val motionYtDash = BoolPref("ls_motion_yt_dash", false)
    val imgOrder = StringPref("ls_img_order")

    // ── Library clean-up ─────────────────────────────────────────────────────
    val mergeVersions = BoolPref("ls_merge_versions", false)
    val splitCollabs = BoolPref("ls_split_collabs", false)

    // ── Achievements ─────────────────────────────────────────────────────────
    val achievementsEnabled = BoolPref("ls_achievements_enabled", true)
    /** Outline of the play level around the 3D card. */
    val cardBorder = BoolPref("ls_card_border", true)
    /** Scrobble progression: 0 bars, 1 curve, 2 running total. */
    val trendMode = IntPref("ls_trend_mode", 0)

    // ── Eco mode ─────────────────────────────────────────────────────────────
    val ecoModeManual = BoolPref("ls_eco_mode_manual", false)
    val ecoModeAuto = BoolPref("ls_eco_mode_auto", false)
    val ecoModeThreshold = IntPref("ls_eco_mode_threshold", 20)
    val ecoModeSystem = BoolPref("ls_eco_mode_system", false)

    /** Animations: 0 full, 1 reduced (short fades, no loops or blur), 2 none (everything appears at once). */
    val animLevel = IntPref("ls_anim_level", 0)

    /** Mode for less powerful devices: "auto" (from the hardware), "on" or "off". See LiteMode. */
    val liteMode = StringPref("ls_lite_mode", "auto")

    // ── Dashboard ────────────────────────────────────────────────────────────
    val showNowPlaying = BoolPref("ls_show_nowplay", true)
    val showRecent = BoolPref("ls_show_recent", true)
    val showPulse = BoolPref("ls_show_pulse", true)
    /** Period of the activity card: 7d, 30d, month or year. */
    val pulsePeriod = StringPref("ls_pulse_period", "7d")
    /** The three tiles under the activity card (ids of PulseTileIds). */
    val pulseTiles = ListPref("ls_pulse_tiles")
    /** Stat cards, recent plays and tiles in the colours of the theme, with pictures. Off: the plain look. */
    val dashColorful = BoolPref("ls_dash_colorful", true)
    val showStats = BoolPref("ls_show_stats", true)
    val showFriends = BoolPref("ls_show_friends", true)
    val showDiscover = BoolPref("ls_show_discover", true)
    val showFavoritesStat = BoolPref("ls_show_favorites", false)
    val showLovedBadge = BoolPref("ls_show_loved_badge", true)
    val showNewsBadge = BoolPref("ls_show_news_badge", true)
    val sectionOrder = ListPref("ls_section_order")
    val statCards = ListPref("ls_stat_cards")
    val favStatMigrated = BoolPref("ls_fav_stat_migrated", false)
    /** Set once the "favourites off by default" change has kept the old setting of existing users. */
    val favDefaultOffMigrated = BoolPref("ls_fav_default_off_migrated", false)
    /** Set once the first-launch defaults (dashboard, effects) have been written for a new user. */
    val newUserDefaults = BoolPref("ls_new_user_defaults", false)
    val dashboardChart = StringPref("ls_dashboard_chart", "calendar")
    val infiniteScroll = BoolPref("ls_infinite_scroll", false)
    val discoverSources = ListPref("ls_discover_sources")
    val discoverSolo = ListPref("ls_discover_solo")
    val discoverSmart = BoolPref("ls_discover_smart", false)
    val discoverV2 = BoolPref("ls_discover_v2", false)
    val discoverTaps = StringPref("ls_discover_taps") // JSON
    val discoverLastFirstP = StringPref("ls_discover_lastfirst_p") // "source|epochMs"
    val discoverLastFirstG = StringPref("ls_discover_lastfirst_g")
    val discoverShown = StringPref("ls_discover_shown") // recently shown recommendations, one per line

    // ── Dashboard header ─────────────────────────────────────────────────────
    val headerSource = StringPref("ls_header_source", "nowplaying")
    val headerPeriod = StringPref("ls_header_period", "overall")
    val headerAnimation = StringPref("ls_header_animation", "fade")
    val headerBlur = DoublePref("ls_header_blur", 0.0)
    val headerCustomUrl = StringPref("ls_header_custom_url")
    val headerLocalB64 = StringPref("ls_header_local_b64")
    val headerMusicAnim = BoolPref("ls_header_music_anim", false)
    val headerFallbackEnabled = BoolPref("ls_header_fallback_enabled", false)
    val headerFallbackType = StringPref("ls_header_fallback_type", "none")
    val headerFallbackPeriod = StringPref("ls_header_fallback_period", "overall")
    val headerFallbackUrl = StringPref("ls_header_fallback_url")

    // ── Friends, favorites, search ───────────────────────────────────────────
    val favProfiles = ListPref("ls_fav_profiles")
    val favFriends = ListPref("ls_fav_friends")

    /** Friends of both services shown together (Last.fm + ListenBrainz connected). */
    val friendsCombine = BoolPref("ls_friends_combine", false)

    /** Same person on both services: "mainName|otherName" (chosen or accepted by the person). */
    val friendLinks = ListPref("ls_friend_links")

    /**
     * Offer to show two friends as one person when they have the same name on both services.
     * Off by default: a stranger can use the same name. Links made by hand always apply.
     */
    val friendsSameName = BoolPref("ls_friends_same_name", false)

    /** Pairs with the same name the person said are not the same person ("mainName|otherName"). */
    val friendLinksNo = ListPref("ls_friend_links_no")
    val recentItems = ListPref("ls_recent_items")
    val recentSearches = ListPref("ls_recent_searches")
    val musicPlatform = StringPref("ls_music_platform") // comma list of spotify | ytmusic | other | all

    // ── Storage ──────────────────────────────────────────────────────────────
    val maxImageBytes = LongPref("ls_max_storage_bytes", 500L * 1024 * 1024)
    val maxVideoBytes = LongPref("ls_max_video_bytes", 500L * 1024 * 1024)
    val maxApiBytes = LongPref("ls_max_api_bytes", 0L)
    val friendsSyncIntervalHours = IntPref("ls_friends_sync_interval_h", 24)

    // ── Favorite folders ─────────────────────────────────────────────────────
    val favFolders = StringPref("ls_fav_folders")        // JSON list of folders
    val folderItems = StringPref("ls_folder_items")      // JSON map: track key -> folder ids
    val folderItemMeta = StringPref("ls_folder_item_meta") // JSON map: track key -> snapshot
    val folderOrder = StringPref("ls_folder_order")      // JSON map: folder id -> track keys

    // ── Updates and sync ─────────────────────────────────────────────────────
    val autoUpdateCheck = BoolPref("ls_auto_update_check", true)
    val betaChannel = BoolPref("ls_beta_channel", false)
    val lastUpdateCheck = LongPref("ls_last_update_check", 0L)
    val scrobbleSyncEnabled = BoolPref("ls_scrobble_sync_enabled", false)
    val scrobbleSyncFreqHours = IntPref("ls_scrobble_sync_freq_hours", 6)

    // ── Notifications ────────────────────────────────────────────────────────
    val notifDailyEnabled = BoolPref("ls_notif_daily_enabled", true)
    val notifWeeklyEnabled = BoolPref("ls_notif_weekly_enabled", true)
    val notifMilestoneEnabled = BoolPref("ls_notif_milestone_enabled", true)
    val notifGrandEnabled = BoolPref("ls_notif_grand_enabled", true)
    // Off by default: a notification at every regular sync makes people swipe the app away by reflex
    val notifSyncEnabled = BoolPref("ls_notif_sync_enabled", false)
    val notifSyncFullEnabled = BoolPref("ls_notif_sync_full_enabled", true)
    val notifSyncProgressDetail = BoolPref("ls_notif_sync_progress_detail", true)
    val notifDownloadEnabled = BoolPref("ls_notif_download_enabled", true)
    val notifNewsEnabled = BoolPref("ls_notif_news_enabled", false)
    val notifMilestoneInterval = IntPref("ls_notif_milestone_interval", 500)
    val notifMilestoneLastCount = IntPref("ls_notif_milestone_last_count", 0)
    val notifGrandLast = IntPref("ls_notif_grand_last", 0)
    val notifDailyHour = IntPref("ls_notif_daily_hour", 21)
    val notifDailyMin = IntPref("ls_notif_daily_min", 0)
    val notifDailyLastDay = IntPref("ls_notif_daily_last_day", 0)
    val notifWeeklyDay = IntPref("ls_notif_weekly_day", 1)
    val notifWeeklyHour = IntPref("ls_notif_weekly_hour", 20)
    val notifWeeklyMin = IntPref("ls_notif_weekly_min", 0)
    val notifWeeklyLastWeek = IntPref("ls_notif_weekly_last_week", 0)
    val notifYearLast = IntPref("ls_notif_year_last", 0)
    val notifNewsLastId = StringPref("ls_notif_news_last_id")
    val newsSeen = ListPref("ls_news_seen")
    val newsReadAllPending = BoolPref("ls_news_readall_pending", false)
    val lastNotifiedUpdateVersion = StringPref("ls_last_notified_update_version")
    val localUpdateNews = StringPref("ls_local_update_news") // JSON of one news item
    val updatePendingVersion = StringPref("ls_update_pending_ver")
    /** Downloaded update package kept for a while, so trying the install again does not download it again. */
    val updateKeptUrl = StringPref("ls_update_kept_url")
    val updateKeptAt = LongPref("ls_update_kept_at", 0L)

    // ── Automatic backup ─────────────────────────────────────────────────────
    val autoBackupEnabled = BoolPref("ls_auto_backup_enabled", false)
    val autoBackupFreq = StringPref("ls_auto_backup_freq", "weekly") // daily | weekly | monthly | yearly
    val autoBackupLast = LongPref("ls_auto_backup_last", 0L)
    val autoBackupDir = StringPref("ls_auto_backup_dir")
    val autoBackupIncludeScrobbles = BoolPref("ls_auto_backup_include_scrobbles", false)

    // ── Widgets and shares ───────────────────────────────────────────────────
    val widgetBg = StringPref("ls_widget_bg", "poster")
    val widgetTint = BoolPref("ls_widget_tint", false)
    /** Artist photos in the Material shapes of the widgets (top artists, artist of the week). */
    val widgetImages = BoolPref("ls_widget_images", true)
    val yearShareProfile = BoolPref("ls_year_share_profile", true)
    val yearSumBg = StringPref("ls_year_sum_bg", "cover")

    /** The look of the app saved while the share style is being changed, so a crash cannot leave it changed. */
    val yearStyleBackup = StringPref("ls_year_style_backup")
    val yearBg = StringPref("ls_year_bg")
    val yearHaptics = BoolPref("ls_year_haptics", true)
    val yearCoverColours = BoolPref("ls_year_cover_colours2", false)
    /** A colour picked in the recap style sheet replaces the colour of each year. */
    val yearOwnColour = BoolPref("ls_year_own_colour", false)

    /** The Wrapped goes to the next slide by itself. */
    val yearAutoPlay = BoolPref("ls_year_auto_play", true)

    /** Tab picked on the Charts page ("all", "habits", "tops", "genres", "roots", "calendar"). */
    val chartsTab = StringPref("ls_charts_tab", "all")

    /** Charts hidden and charts pinned on top, by section number, comma separated (Charts › Filters). */
    val chartsHidden = StringPref("ls_charts_hidden")
    val chartsPinned = StringPref("ls_charts_pinned")

    /** How the hours of the day are drawn on the Charts page: "bars" or "clock". */
    val chartsHours = StringPref("ls_charts_hours", "bars")

    /** Vibrations on the beats of a 30 s preview (song pages). The "haptic feedback" setting comes first. */
    val previewHaptics = BoolPref("ls_preview_haptics", true)
}
