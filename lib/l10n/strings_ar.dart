// lib/l10n/strings_ar.dart
// ══════════════════════════════════════════════════════════════════════════
//  Arabic
// ══════════════════════════════════════════════════════════════════════════

import '../services/data_source.dart';
import "app_strings.dart";

class AppStringsAr implements AppStrings {
  const AppStringsAr();

  @override String get period7day => 'أسبوع';
  @override String get period1month => 'شهر';
  @override String get period3month => '3 أشهر';
  @override String get period6month => '6 أشهر';
  @override String get period12month => 'سنة';
  @override String get periodOverall => 'كل الأوقات';
  @override String get navDashboard => 'الرئيسية';
  @override String get navSearch => 'بحث';
  @override String get navRankings => 'الترتيب';
  @override String get navCharts => 'الرسوم البيانية';
  @override String get navHistory => 'السجل';
  @override String get navSettings => 'الإعدادات';
  @override String get cacheTitle => 'التخزين';
  @override String get cacheUsage => 'الاستخدام';
  @override String get cacheLimit => 'حد التخزين';
  @override String get cacheLimitHint => 'عند بلوغ الحد، تُحذف الصور الأقل استخدامًا تلقائيًا.';
  @override String get cacheClearSection => 'مسح';
  @override String get cacheImages => 'الصور';
  @override String get cacheImagesSubtitle => 'أغلفة الفنانين والألبومات والمقاطع';
  @override String get cacheApiData => 'بيانات API';
  @override String get cacheApiDataSubtitle => 'أفضل الفنانين والألبومات والمقاطع الأخيرة…';
  @override String get cacheScrobbles => 'سجل التشغيل';
  @override String get cacheScrobblesSubtitle => DataSource.lb ? 'سجل استماعك الكامل الذي تم تنزيله من ListenBrainz' : 'سجل استماعك الكامل الذي تم تنزيله من Last.fm';
  @override String get cacheClearBtn => 'مسح';
  @override String get cacheConfirmScrobblesTitle => 'مسح سجل التشغيل؟';
  @override String get cacheConfirmScrobblesBody => 'سيُحذف السجل بالكامل ويُعاد تنزيله عند التشغيل التالي.';
  @override String get cacheConfirmAllTitle => 'مسح كل التخزين المؤقت؟';
  @override String get cacheConfirmAllBody => 'ستُحذف الصور وبيانات API وسجل التشغيل بالكامل.';
  @override String get cacheDelete => 'حذف';
  @override String get commonArtists => 'الفنانون';
  @override String get commonAlbums => 'الألبومات';
  @override String get commonTracks => 'المقاطع';
  @override String get commonNoResults => 'لا توجد نتائج';
  @override String get commonRetry => 'إعادة المحاولة';
  @override String get commonCancel => 'إلغاء';
  @override String get commonApply => 'تطبيق';
  @override String get commonPlays => 'مرات التشغيل';
  @override String get commonListeners => 'مستمعون';
  @override String get commonNowPlayingBadge => 'مباشر';
  @override String get commonNowPlayingLong => 'قيد الاستماع الآن';
  @override String get commonRecentTracks => 'المقاطع الأخيرة';
  @override String get commonNoRecentTracks => 'لا توجد مقاطع حديثة';
  @override String get commonTopArtists => 'أفضل الفنانين';
  @override String get rankingsTitle => 'الترتيب';
  @override String get rankingsPodium => 'منصة التتويج';
  @override String get rankingsContinued => 'بقية الترتيب';
  @override String get rankingsAllYears => 'كل السنوات';
  @override String get chartsTitle => 'الرسوم البيانية';
  @override String get chartsMonthly => 'التشغيلات (12 شهرًا)';
  @override String get chartsArtistDist => 'أفضل الفنانين (التوزيع)';
  @override String get chartsMainstreamTitle => 'المشهور مقابل الجواهر الخفية';
  @override String get chartsMainstreamSubtitle => 'الشعبية العالمية لفنانيك المفضلين.';
  @override String get chartsCompute => 'احسب';
  @override String get chartsRecompute => 'إعادة الحساب';
  @override String get chartsGem => 'جوهرة خفية';
  @override String get chartsMainstream => 'مشهور';
  @override String get historyTitle => 'السجل';
  @override String get historySubtitle => 'استماعك، يومًا بيوم';
  @override String get historyToday => 'اليوم';
  @override String get historySelectDate => 'اختر تاريخًا';
  @override String get historyChronological => 'زمني';
  @override String get historyList => 'قائمة';
  @override String get historyStats => 'إحصائيات';
  @override String get historyNoTracks => 'لا استماع في هذا اليوم';
  @override String get historyTopArtists => 'أفضل الفنانين';
  @override String get historyTopAlbums => 'أفضل الألبومات';
  @override String get historyTopTracks => 'أفضل المقاطع';
  @override String get historyHourTracks => 'مقطع';
  @override String get searchTitle => 'بحث';
  @override String get searchProfiles => 'الملفات الشخصية';
  @override String get searchHintBar => 'فنان أو ألبوم أو مقطع أو ملف شخصي…';
  @override String get searchHintProfiles => DataSource.lb ? 'ابحث عن مستخدم ListenBrainz' : 'ابحث عن مستخدم Last.fm';
  @override String get searchHintArtists => 'ابحث عن فنان';
  @override String get searchHintAlbums => 'ابحث عن ألبوم';
  @override String get searchHintTracks => 'ابحث عن أغنية';
  @override String get searchTypePrompt => 'اكتب في شريط البحث أعلاه';
  @override String get searchAll => 'الكل';
  @override String get searchFolders => 'المجلدات';
  @override String get searchFoldersHint => 'أنشئ مجلدًا لحفظ المقاطع أو الألبومات أو الفنانين.';
  @override String get perDay => 'يوميًا';
  @override String get activityDays => 'أيام النشاط';
  @override String get dashStats => 'إحصائيات';
  @override String get dashTopTracks => 'أفضل المقاطع';
  @override String get dashFriends => 'الأصدقاء';
  @override String get dashRefresh => 'تحديث';
  @override String get dashRefreshFriends => 'تحديث الأصدقاء';
  @override String get dashScrobbles => 'تشغيلات';
  @override String get dashScrobblesPerDay => 'يوميًا';
  @override String get dashDaysActive => 'أيام النشاط';
  @override String get dashLastTrack => 'آخر تشغيل';
  @override String get dashArtist1 => 'الفنان رقم 1';
  @override String get dashAlbum1 => 'الألبوم رقم 1';
  @override String get dashTrack1 => 'المقطع رقم 1';
  @override String get dashNoFriends => 'لم يُعثر على أصدقاء';
  @override String get dashResetCache => 'إعادة تعيين التخزين المؤقت';
  @override String get dashResetCacheConfirm => DataSource.lb ? 'ستُحذف كل بيانات التشغيل المخزنة محليًا ويُعاد تنزيلها من ListenBrainz.' : 'ستُحذف كل بيانات التشغيل المخزنة محليًا ويُعاد تنزيلها من Last.fm.';
  @override String get dashFriendsActivity => DataSource.lb ? 'نشاط أصدقائك على ListenBrainz' : 'نشاط أصدقائك على Last.fm';
  @override String get settingsTitle => 'الإعدادات';
  @override String get settingsAppearance => 'المظهر';
  @override String get settingsTheme => 'السمة';
  @override String get settingsThemeAuto => 'تلقائي';
  @override String get settingsThemeLight => 'فاتح';
  @override String get settingsThemeDark => 'داكن';
  @override String get settingsAccentColor => 'لون التمييز';
  @override String get settingsAccentAuto => 'تلقائي';
  @override String get settingsCustomColor => 'مخصص';
  @override String get settingsCustomColorEdit => 'تعديل';
  @override String get settingsDynamicColor => 'لون ديناميكي';
  @override String get settingsDayNightAccent          => 'لون النهار/الليل';
  @override String get settingsDayNightAccentToggle    => 'ألوان مختلفة للنهار والليل';
  @override String get settingsDayNightAccentToggleSub => 'يستخدم لون تمييز مختلف للسمة الداكنة.';
  @override String get settingsDayNightAccentDark      => 'اللون (السمة الداكنة)';
  @override String get settingsDayNightUseHours        => 'استخدام ساعات محددة';
  @override String get settingsDayNightUseHoursSub     => 'يغيّر اللون حسب الوقت بدلاً من السمة النشطة.';
  @override String get settingsDayNightDayStart        => 'يبدأ النهار في';
  @override String get settingsDayNightNightStart      => 'يبدأ الليل في';
  @override String get settingsMaterialYou => 'Material You';
  @override String get settingsMaterialYouSub => 'يستخدم ألوان خلفية Android (Android 12 أو أحدث)';
  @override String get settingsMusicColor => 'لون من الموسيقى';
  @override String get settingsMusicColorSub => 'يستخرج لون التمييز من غلاف المقطوعة قيد التشغيل';
  @override String get settingsMusicColorNote => 'يستبدل اللون السائد في غلاف الألبوم الحالي لون التمييز.';
  @override String get settingsMusicColorLocked => 'عطّل Material You أولًا';
  @override String get settingsStartupPage => 'صفحة البدء';
  @override String get settingsStartupTab => 'التبويب عند التشغيل';
  @override String get settingsDashboardSection => 'الرئيسية';
  @override String get settingsHeaderImage => 'صورة الرأس';
  @override String get settingsHeaderImageSub => 'يُعرض الغلاف المختار كخلفية للشاشة الرئيسية.';
  @override String get settingsHeaderSource => 'المصدر';
  @override String get settingsHeaderPeriod => 'الفترة';
  @override String get settingsHeaderAnimation => 'الانتقال';
  @override String get settingsHeaderAnimationSub => 'الحركة عند تغيّر الغلاف.';
  @override String get settingsHeaderBlur => 'التمويه';
  @override String get settingsHeaderBlurNone => 'بلا';
  @override String get settingsHeaderCustomUrl => 'رابط الصورة';
  @override String get settingsHeaderCustomUrlHint => 'https://example.com/image.jpg';
  @override String get settingsHeaderCustomUrlSub => 'الصق الرابط المباشر لصورة (jpg، png، webp…).';
  @override String get settingsHeaderApply => 'تطبيق';
  @override String get settingsHeaderFallback => 'الصورة الافتراضية';
  @override String get settingsHeaderFallbackSub => 'الصورة التي تظهر في الترويسة عندما لا تُشغَّل أي موسيقى.';
  @override String get settingsHeaderFallbackUrlLabel => 'رابط الصورة الافتراضية';
  @override String get settingsVisibleSections => 'الأقسام الظاهرة';
  @override String get settingsNowPlayingSection => 'قيد التشغيل الآن';
  @override String get settingsStatsSection => 'إحصائيات';
  @override String get settingsTopArtistsSection => 'أفضل الفنانين';
  @override String get settingsTopTracksSection => 'أفضل المقاطع';
  @override String get settingsFriendsSection => 'الأصدقاء';
  @override String get settingsFriendsSectionSub => DataSource.lb ? 'نشاط أصدقائك على ListenBrainz' : 'نشاط أصدقائك على Last.fm';
  @override String get settingsAccount => 'الحساب';
  @override String get settingsConnectedProfile => DataSource.lb ? 'ملف ListenBrainz المتصل' : 'ملف Last.fm المتصل';
  @override String get settingsLogout => 'تسجيل الخروج';
  @override String get settingsLogoutTitle => 'تسجيل الخروج؟';
  @override String get settingsLogoutContent => 'سيتم حذف بيانات اعتمادك.';
  @override String get settingsLogoutConfirm => 'تسجيل الخروج';
  @override String get settingsBackup => 'النسخ الاحتياطي والاستعادة';
  @override String get settingsExport => 'تصدير الإعدادات';
  @override String get settingsExportSub => 'ينسخ إعداداتك بصيغة JSON إلى الحافظة لحفظها أو مشاركتها';
  @override String get settingsImport => 'استعادة نسخة احتياطية';
  @override String get settingsImportSub => 'يستعيد إعداداتك من ملف JSON صدّرته سابقًا';
  @override String get settingsBackupInfo => 'يشمل: السمة، الألوان، مفتاح API، اسم المستخدم، الرأس، المفضلة. متوافق بين الإصدارات.';
  @override String get settingsUpdates => 'التحديثات';
  @override String get settingsAutoUpdate => 'فحص تلقائي';
  @override String get settingsAutoUpdateSub => 'يتحقق من وجود إصدار جديد في الخلفية مرة واحدة يوميًا.';
  @override String get settingsCheckNow => 'فحص الآن';
  @override String get settingsUpToDate => 'محدّث';
  @override String get settingsCheckFailed => 'تعذّر التحقق من التحديثات. تحقّق من اتصالك بالإنترنت وحاول مرة أخرى.';
  @override String get settingsDownload => 'تنزيل';
  @override String get settingsViewRelease => 'عرض';
  @override String get settingsAbout => 'حول';
  @override String get settingsVersion => 'الإصدار';
  @override String get settingsWebVersion => 'إصدار الويب';
  @override String get settingsWebVersionSub => 'sanobld.github.io/LastStats';
  @override String get settingsSourceCode => 'الكود المصدري';
  @override String get settingsSourceCodeSub => 'github.com/SanoBld/LastStats-App';
  @override String get settingsLanguage => 'اللغة';
  @override String get settingsAboutProjectDesc => 'LastStats مشروع شخصي مفتوح المصدر. قد يحتوي على أخطاء.';
  @override String get settingsAboutSupport => 'ادعم المشروع';
  @override String get settingsAboutSupportSub => '⭐ اترك نجمة على GitHub';
  @override String get settingsFaq => 'الأسئلة الشائعة';
  @override String get headerNowPlaying => 'قيد التشغيل الآن';
  @override String get headerTopTrack => 'المقطع رقم 1';
  @override String get headerTopAlbum => 'الألبوم رقم 1';
  @override String get headerTopArtist => 'الفنان رقم 1';
  @override String get headerCustomImage => 'صورة مخصصة';
  @override String get headerThemeColor => 'لون السمة';
  @override String get headerAnimNone => 'بلا';
  @override String get headerAnimFade => 'تلاشي';
  @override String get headerAnimSlide => 'انزلاق';
  @override String get headerAnimZoom => 'تكبير';
  @override String get headerPeriodWeek => 'أسبوع';
  @override String get headerPeriodMonth => 'شهر';
  @override String get headerPeriodAllTime => 'كل الأوقات';
  @override String get colorPickerTitle => 'لون مخصص';
  @override String get colorPickerHue => 'درجة اللون';
  @override String get colorPickerSaturation => 'التشبع';
  @override String get colorPickerBrightness => 'السطوع';
  @override String get colorPickerQuickColors => 'ألوان سريعة';
  @override String get colorPickerInvalid => 'تنسيق غير صالح';
  @override String get colorCustomTooltip => 'مخصص';
  @override String get exportTitle => 'تصدير الإعدادات';
  @override String get exportFilename => 'اسم الملف';
  @override String get exportJsonContent => 'محتوى JSON';
  @override String get exportInfo => 'انسخ JSON هذا، الصقه في ملف نصي وسمّه بامتداد .json';
  @override String get exportCopy => 'نسخ JSON';
  @override String get exportCopied => 'تم النسخ!';
  @override String get importTitle => 'استعادة نسخة احتياطية';
  @override String get importHintLabel => 'الصق نسخة LastStats الاحتياطية هنا.';
  @override String get importEmpty => 'لا يوجد ما يمكن استيراده: الحقل فارغ. الصق ملف JSON الذي صدّرته من LastStats.';
  @override String get importInvalidJson => 'JSON غير صالح.';
  @override String get importUnknownFile => 'ملف غير معروف.';
  @override String get importInvalidFormat => 'تنسيق غير صالح.';
  @override String get importSuccess => 'تمت استعادة الإعدادات بنجاح ✓';
  @override String get importRestore => 'استعادة';
  @override String get setupImportJson => 'استيراد JSON';
  @override String get setupImportHintLabel => 'الصق محتوى ملف JSON أدناه.';
  @override String get setupImportNote => '{ "username": "…", "api_key": "…" }';
  @override String get setupImportFormat => '{ "username": "...", "api_key": "..." }';
  @override String get setupInvalidFields => 'JSON غير صالح: الحقلان "username" أو "api_key" مفقودان.';
  @override String get detailTracklist => 'المقاطع';
  @override String get detailAlbumLabel => 'الألبوم';
  @override String get detailDuration => 'المدة';
  @override String get detailTopTracks => 'المقاطع الشائعة';
  @override String get detailTopAlbums => 'الألبومات الشائعة';
  @override String get detailBioReadMore => 'قراءة المزيد';
  @override String get detailBioReadLess => 'عرض أقل';
  @override String get detailUserPlays => 'استماعاتك';
  @override String get detailGlobalPlays => 'إجمالي مرات التشغيل';
  @override String get detailUserRank => 'الترتيب';
  @override String get detailUserRankNA => 'غير متاح';
  @override String get detailGlobalListeners => 'مستمعون';
  @override String get detailPeriod => 'الفترة';
  @override String get detailBiography => 'السيرة الذاتية';
  @override String get detailGlobalListenersLabel => 'المستمعون';
  @override String get detailTranslate => 'ترجمة';
  @override String get detailShowOriginal => 'عرض النص الأصلي';
  @override String get detailLyrics => 'كلمات الأغنية';
  @override String get detailLyricsNotFound => 'كلمات الأغنية غير متوفرة';
  @override String get detailCopyLyrics => 'نسخ الكلمات';
  @override String get detailLyricsCopied => 'تم نسخ الكلمات';

  @override String get detailShoutbox => 'صندوق تعليقات Last.fm';
  @override String get detailShoutboxReply => 'الرد';  @override String get dashPerWeek => 'أسبوعيًا';
  @override String get onboardSkip => 'تخطي';
  @override String get onboardNext => 'التالي';
  @override String get onboardFinish => 'إنهاء';
  @override String get onboardBack => 'رجوع';
  @override String get onboardAppearanceTitle => 'خصّص أسلوبك';
  @override String get onboardAppearanceSub => 'اختر السمة الفاتحة أو الداكنة، ولون التمييز، وخيارات العرض.';
  @override String get onboardNotifTitle => 'ابقَ على اطلاع';
  @override String get onboardNotifSub => 'اختر الإشعارات التي تريد استلامها، وهل يجب أن يهتز الهاتف.';
  @override String get onboardFavTitle => 'ملفاتك المفضلة';
  @override String get onboardFavSub => DataSource.lb ? 'أضف أصدقاءك على ListenBrainz للوصول إلى ملفاتهم الشخصية بسرعة من داخل التطبيق.' : 'أضف أصدقاءك على Last.fm للوصول إلى ملفاتهم الشخصية بسرعة من داخل التطبيق.';
  @override String get onboardFavHint => DataSource.lb ? 'اسم مستخدم ListenBrainz' : 'اسم مستخدم Last.fm';
  @override String get onboardFavAdd => 'إضافة';
  @override String get onboardFavEmpty => 'لا توجد مفضلة بعد';
  @override String get onboardFavSearchHint => DataSource.lb ? 'ابحث عن ملف ListenBrainz…' : 'ابحث عن ملف Last.fm…';
  @override String get onboardFavNoResults => 'لم يُعثر على ملف شخصي';
  @override String get onboardFavFriendsTitle => DataSource.lb ? 'أصدقاؤك على ListenBrainz' : 'أصدقاؤك على Last.fm';
  @override String get onboardFavNoFriends => 'لا يوجد أصدقاء في هذا الحساب';
  @override String get onboardFavSelected => 'المفضلة المختارة';
  @override String get onboardDashTitle => 'شاشتك الرئيسية';
  @override String get onboardDashSub => 'اختر الأقسام التي تريد عرضها في الشاشة الرئيسية. يمكنك تغييرها لاحقًا من الإعدادات.';
  @override String get onboardStartupTitle => 'شاشة البدء';
  @override String get onboardStartupSub => 'اختر علامة التبويب التي تُفتح أولًا عند تشغيل التطبيق.';
  @override String get onboardPlatformTitle => 'على ماذا تستمع للموسيقى؟';
  @override String get onboardPlatformSub => 'أخبرنا أين تستمع إلى الموسيقى. سيعرض التطبيق الروابط المفيدة فقط في صفحات الأغاني والفنانين والألبومات.';
  @override String get platformLastfm => 'Last.fm';
  @override String get platformSpotify => 'Spotify';
  @override String get platformYtMusic => 'YouTube Music';
  @override String get platformOther => 'أخرى / عرض الكل';
  @override String get settingsMusicPlatform => 'منصة الموسيقى';
  @override String get settingsMusicPlatformSub => 'يعرض في صفحات الفنان والألبوم والمقطوعة روابط خدمة الموسيقى التي اخترتها فقط';
  @override String get settingsShowAllPlatformLinks => 'عرض الكل دائمًا';
  @override String get settingsShowAllPlatformLinksSub => DataSource.lb ? 'تجاهل الفلتر وعرض كل رابط (ListenBrainz، Spotify، YT Music، الويب)' : 'تجاهل الفلتر وعرض كل رابط (Last.fm، Spotify، YT Music، الويب)';
  @override String get onboardUpdatesTitle => 'التحديثات';
  @override String get onboardUpdatesSub => 'يتحقق التطبيق تلقائيًا مما إذا كان هناك إصدار جديد متاح.';
  @override String get onboardPreview => 'معاينة';
  @override String get onboardPreviewButton => 'زر';
  @override String get onboardPreviewOutline => 'الزر الرئيسي';
  @override String get onboardPreviewText => 'نص تجريبي';
  @override String get onboardPreviewBubble => 'فقاعة';
  @override String get onboardDisplay => 'العرض';
  @override String get onboardOledTitle => 'أسود OLED حقيقي';
  @override String get onboardOledSub => 'تصبح الخلفية سوداء تمامًا في الوضع الداكن، مما يوفر البطارية على شاشات OLED.';
  @override String get onboardArtworkColorTitle => 'لون من الغلاف';
  @override String get onboardArtworkColorSub => 'يتكيّف لون التمييز في التطبيق تلقائيًا مع غلاف الأغنية التي يجري تشغيلها حاليًا.';
  @override String get onboardNewsTitle => 'إشعارات الأخبار';
  @override String get onboardNewsSub => 'يصلك إشعار عند إضافة ميزة جديدة أو إصلاح مشكلة.';
  @override String get onboardNewsBadgeTitle => 'نقطة الأخبار';
  @override String get onboardNewsBadgeSub => 'تظهر نقطة على الجرس في الشاشة الرئيسية عندما يوجد شيء جديد للقراءة.';
  @override String get onboardHapticTitle => 'الاستجابة اللمسية';
  @override String get onboardHapticSub => 'يهتز الهاتف اهتزازًا خفيفًا عند لمس الأزرار والعناصر المهمة.';
  @override String get onboardRecaps => 'الملخصات';
  @override String get onboardDailyRecapTitle => 'الملخص اليومي';
  @override String get onboardDailyRecapSub => 'احصل كل يوم على ملخص لما استمعت إليه.';
  @override String get onboardWeeklyRecapTitle => 'الملخص الأسبوعي';
  @override String get onboardWeeklyRecapSub => 'احصل كل أسبوع على قائمة بأكثر الفنانين والألبومات والأغاني التي استمعت إليها.';
  @override String get onboardMilestonesSection => 'محطات التشغيل';
  @override String get onboardMilestonesTitle => 'المحطات';
  @override String get onboardMilestonesSub => 'يصلك إشعار تهنئة عندما يصل عدد مرات الاستماع إلى رقم مستدير.';
  @override String get onboardGrandMilestonesTitle => 'المحطات الكبرى';
  @override String get onboardGrandMilestonesSub => 'يظهر احتفال خاص عندما تصل إلى عدد كبير جدًا من مرات الاستماع.';
  @override String get onboardDynamicColorSub => 'يستخدم التطبيق ألوان خلفية الشاشة. هذا الخيار متاح بدءًا من Android 12.';
  @override String get onboardBetaTitle => 'تحديثات تجريبية';
  @override String get onboardBetaSub => 'احصل على النسخ التجريبية قبل الجميع. قد تحتوي على أخطاء.';
  @override String get notifDetailTitle => 'إشعار';
  @override String get notifDetailOpenLink => 'فتح الرابط';
  @override String get settingsCheckingUpdates => 'جارٍ التحقق من التحديثات…';
  @override String get settingsTapToDownload => 'اضغط للتنزيل';
  @override String get detailLookingForPreview => 'جارٍ البحث عن معاينة…';
  @override String get detailPreview30Sec => 'معاينة · 30 ثانية';
  @override String get setupTagline => DataSource.lb ? 'إحصائياتك على ListenBrainz، بحلة جديدة.' : 'إحصائياتك على Last.fm، بحلة جديدة.';
  @override String get setupAnalyseProfile => 'تحليل ملف شخصي';
  @override String get setupConnecting => 'جارٍ الاتصال…';
  @override String get setupStartAnalysis => 'بدء التحليل';
  @override String get setupOr => 'أو';
  @override String get setupUsernameLabel => 'اسم مستخدم Last.fm';
  @override String get setupApiKeyLabel => 'مفتاح Last.fm API';
  @override String get setupApiKeyHint => 'مفتاح سداسي عشري من 32 حرفًا';
  @override String get setupApiKeyPrivacyNote => 'يُحفظ مفتاحك على هذا الجهاز فقط ولا يُرسل أبدًا إلى أي طرف ثالث.';
  @override String get setupRememberMe => 'تذكرني';
  @override String get setupGetApiKey => 'احصل على مفتاح API مجانًا';
  @override String get setupWelcomeBanner => 'مرحبًا بك في LastStats!';
  @override String get setupOneTimeImportNote => 'استيراد لمرة واحدة، عمليات التشغيل القادمة ستكون فورية.';
  @override String get dashTapToDownload => 'اضغط للتنزيل.';
  @override String get dashWeekLabel => 'هذا الأسبوع';
  @override String get dashMonthLabel => 'هذا الشهر';
  @override String get dashYearLabel => 'هذه السنة';
  @override String get dashTopArtistLabel => 'أفضل فنان';
  @override String get dashTopTrackLabel => 'أفضل مقطع';
  @override String get dashScrobblesLabel => 'التشغيلات';
  @override String get newsTypeFeatures => 'ميزات';
  @override String get newsTypeFixes => 'إصلاحات';
  @override String get newsTypeUpdates => 'تحديثات';
  @override String get newsTypeAlerts => 'تنبيهات';
  @override String get newsTypeInfo => 'معلومات';
  @override String get newsWhatsNew => 'ما الجديد';
  @override String get newsFilters => 'الفلاتر';
  @override String get newsAll => 'الكل';
  @override String get newsAnyDate => 'أي تاريخ';
  @override String get newsNoNewsYet => 'لا توجد أخبار بعد';
  @override String get settingsNotifications => 'الإشعارات';
  @override String get settingsCache => 'التخزين المؤقت';
  @override String get settingsCardAppearanceSub => 'السمة، التمييز، التخطيط، Material You';
  @override String get settingsCardDashboardSub => 'صورة الرأس، الأقسام الظاهرة، بطاقات الإحصائيات';
  @override String get settingsCardStartupSub => 'التبويب المعروض عند تشغيل التطبيق';
  @override String get settingsCardNotificationsSub => 'المحطات، الملخصات اليومية والأسبوعية';
  @override String get settingsSync => 'المزامنة';
  @override String get settingsCardSyncSub => 'مزامنة تلقائية للتشغيلات في الخلفية';
  @override String get settingsCardAccountSub => DataSource.lb ? 'ملف ListenBrainz المتصل، تسجيل الخروج' : 'ملف Last.fm المتصل، تسجيل الخروج';
  @override String get settingsCardCacheSub => 'السجل، الصور، بيانات API';
  @override String get settingsCardBackupSub => 'تصدير واستعادة إعداداتك';
  @override String get settingsCardUpdatesSub => 'التحقق من الإصدارات الجديدة';
  @override String get settingsCardAboutSub => 'الإصدار، الكود المصدري، الاعتمادات';
  @override String get settingsCardFaqSub => 'التشغيل، المنصات، المصدر المفتوح';
  @override String get settingsRestartNotice => 'تتطلب بعض الإعدادات إعادة تشغيل التطبيق لتصبح فعّالة بالكامل.';
  @override String get syncPageTitle => 'مزامنة التشغيلات';
  @override String get syncAutoTitle => 'المزامنة التلقائية';
  @override String get syncAutoSubtitle => 'تزامن سجلك في الخلفية على فترات منتظمة';
  @override String get syncFrequencyLabel => 'التكرار';
  @override String get syncFrequencyDaily => 'مرة واحدة يوميًا';
  @override String get syncManualTitle => 'المزامنة اليدوية';
  @override String get syncNowButton => 'مزامنة الآن';
  @override String get syncInProgress => 'جارٍ المزامنة…';
  @override String get syncLastSyncLabel => 'آخر مزامنة';
  @override String get syncNeverLabel => 'أبدًا';
  @override String get syncTotalScrobblesLabel => 'التشغيلات المخزنة';
  @override String get syncUpToDateMsg => 'السجل محدّث: لا توجد scrobbles جديدة للتنزيل';
  @override String get syncNotifNote => 'يظهر إشعار بالتقدم أثناء المزامنة الكاملة.';
  @override String get pcModeLayout => 'التخطيط';
  @override String get pcModeNavLayout => 'تخطيط التنقل';
  @override String get pcModeAuto => 'تلقائي';
  @override String get pcModeSideRail => 'الشريط الجانبي';
  @override String get pcModeBottomBar => 'الشريط السفلي';
  @override String get pcModeHintAuto => 'الشريط الجانبي على الشاشات العريضة (≥ 720 dp)، والشريط السفلي على الشاشات الضيقة.';
  @override String get pcModeHintOn => 'استخدام الشريط الجانبي للتنقل دائمًا، بغض النظر عن حجم الشاشة.';
  @override String get pcModeHintOff => 'استخدام الشريط السفلي للتنقل دائمًا، بغض النظر عن حجم الشاشة.';
  @override String get aboutTagline => DataSource.lb ? 'رفيقك لإحصائيات ListenBrainz' : 'رفيقك لإحصائيات Last.fm';
  @override String get aboutAppInfo => 'معلومات التطبيق';
  @override String get aboutScrobbleDownloader => 'أداة تنزيل التشغيلات';
  @override String get aboutScrobbleDownloaderSub => 'نزّل سجل scrobbles بالكامل واحفظه في ملف';
  @override String get aboutPoweredBy => 'مدعوم بواسطة';
  @override String get aboutImageDisclaimer => 'تُجلب صور الفنانين والألبومات والمقاطع تلقائيًا من هذه المصادر وقد تكون أحيانًا غير صحيحة أو لا تطابق المحتوى الفعلي.';
  @override String get aboutFooter => 'صُنع بـ ❤️ · غير مرتبط بـ Last.fm';
  @override String get updatesCurrentVersion => 'الإصدار الحالي';
  @override String get updatesBetaTitle => 'التحديثات التجريبية';
  @override String get updatesBetaSub => 'وصول مبكر إلى الإصدارات التجريبية';
  @override String get backupWhatsIncluded => 'ما الذي يتضمنه';
  @override String get backupDownloadFile => 'يُنزّل ملف .json';
  @override String get backupChooseFile => 'اختر ملف نسخة احتياطية';
  @override String get backupFileSaved => 'تم حفظ النسخة الاحتياطية';
  @override String get backupFileSaveFailed => 'تعذّر حفظ ملف النسخة الاحتياطية. تأكّد من وجود مساحة كافية ومن أن التطبيق يستطيع الكتابة في المجلد، ثم حاول مجددًا.';
  @override String get setupRestoreBackup => 'استعادة نسخة احتياطية';
  @override String get setupRestoreBackupSub => 'استعد حسابك وإعداداتك من ملف نسخة احتياطية بصيغة .json.';
  @override String get backupRestoreKeysTitle => 'استعادة مفاتيح API';
  @override String get backupRestoreKeysDesc => 'اختر مفاتيح Last.fm التي تريد استعادتها من هذه النسخة الاحتياطية.';
  @override String get backupRestoreApiKeyLabel => 'مفتاح API';
  @override String get backupRestoreSecretKeyLabel => 'المفتاح السري';
  @override String get backupIncludeFoldersLabel => 'تضمين المجلدات';
  @override String get backupIncludeFoldersDesc => 'يشمل مجلدات المقاطع الخاصة بك ومحتواها.';
  @override String get backupIncludeKeysDesc => 'تضمين المفاتيح في الملف المُصدَّر';

  @override String get backupIncludeThemesLabel => 'تصدير السمات';
  @override String get backupIncludeThemesDesc => 'يتيح لك مشاركة المظهر فقط (الألوان، النمط) مع شخص آخر.';

  @override String get backupAutoTitle => 'النسخ الاحتياطي التلقائي';
  @override String get backupAutoEnableLabel => 'تفعيل النسخ الاحتياطي التلقائي';
  @override String get backupAutoEnableDesc => 'يحفظ نسخة احتياطية تلقائيًا حسب الفاصل الزمني المحدد أدناه.';
  @override String get backupAutoFreqLabel => 'التكرار';
  @override String get backupAutoFreqDaily => 'كل يوم';
  @override String get backupAutoFreqWeekly => 'كل أسبوع';
  @override String get backupAutoFreqMonthly => 'كل شهر';
  @override String get backupAutoFreqYearly => 'كل سنة';
  @override String get backupAutoFolderLabel => 'مجلد النسخ الاحتياطي';
  @override String get backupAutoFolderDefault => 'المجلد الافتراضي للتطبيق';
  @override String backupAutoNextLabel(String date) => 'النسخة القادمة: $date';  @override String get backupIncludeScrobblesLabel => 'تضمين كامل السجل';
  @override String get backupIncludeScrobblesDesc => 'يضيف كل المقاطع التي استمعت إليها منذ البداية (قد يكون كبير الحجم).';

  @override String get backupScrobblesSlowWarning => 'قد يستغرق هذا بعض الوقت وهو أبطأ من النسخة الاحتياطية العادية.';  @override String backupExportedOn(String date) => 'نسخة احتياطية بتاريخ $date';
  @override String get backupScrobblesErrorTitle => 'خطأ في السجل';
  @override String get backupScrobblesErrorDesc => 'يبدو أن بعض سنوات السجل تالفة في هذا الملف. ماذا تريد أن تفعل؟';
  @override String get backupScrobblesKeepAnyway => 'المتابعة على أي حال';
  @override String get backupScrobblesCancel => 'إلغاء السجل';
  @override String get backupScrobblesSkipRefetch => 'تخطي وإعادة التحميل عبر الإنترنت';  @override String get settingsCrashLog => 'سجل الأخطاء';
  @override String get backupCrashLogDesc => 'يسجل الأخطاء التي يواجهها التطبيق، مفيد للإبلاغ عن مشكلة.';
  @override String get backupCrashLogShare => 'مشاركة السجل';
  @override String get backupCrashLogClear => 'مسح السجل';
  @override String get backupCrashLogEmpty => 'لا توجد أخطاء مسجلة';
  @override String get backupCrashLogCleared => 'تم مسح السجل';
  @override String get backupCrashLogClearConfirm => 'مسح سجل الأخطاء؟';
  @override String get faqSectionLabel => 'الأسئلة الشائعة';
  @override String get backupOverwriteWarning => 'ستؤدي استعادة نسخة احتياطية إلى استبدال إعداداتك الحالية.';
  @override String get faqOpenSourceBadge => 'LastStats مشروع مجاني ومفتوح المصدر صنعه SanoBld بـ ❤️.';
  @override String get cacheUnlimited => 'غير محدود';
  @override String get cacheTotalUsed => 'إجمالي المستخدم';
  @override String get cacheScrobblesShort => 'التشغيلات';
  @override String get restartHintFeatures => 'قد تتطلب بعض الميزات إعادة تشغيل التطبيق لتصبح فعّالة.';
  @override String get reorderCardsTitle => 'إعادة ترتيب البطاقات';
  @override String get commonSave => 'حفظ';
  @override String get dashFallbackWhenNoMusic => 'عند عدم تشغيل أي موسيقى';
  @override String get dashFallbackChooseDisplay => 'اختر ما يُعرض كخلفية بدلًا من ذلك';
  @override String get dashFallbackPeriodLabel => 'فترة المركز الأول المعروض';
  @override String get fallbackPeriod1Week => 'أسبوع واحد';
  @override String get fallbackPeriod1Month => 'شهر واحد';
  @override String get fallbackPeriodAllTime => 'كل الأوقات';
  @override String get fallbackTypeNothing => 'لا شيء';
  @override String get fallbackTypeTopTrack => 'أفضل مقطع';
  @override String get fallbackTypeTopAlbum => 'أفضل ألبوم';
  @override String get fallbackTypeTopArtist => 'أفضل فنان';
  @override String get fallbackTypeCustomImage => 'صورة مخصصة';
  @override String get fallbackWillShowCustomUrl => 'سيُعرض: رابط صورة مخصصة';
  @override String get dashAnimationBlurSection => 'الحركة والتمويه';
  @override String get dashMusicAnimationTitle => 'خلفية موسيقى متحركة';
  @override String get dashMusicAnimationSub => 'عند تشغيل الموسيقى تتحول صورة الرأس إلى خلفية حيّة: ضبابية وألوان منسابة وتنفّس هادئ.';
  @override String get dashMusicAnimationInfo => 'الضبابية تلقائية في هذا الوضع (المنزلق بلا تأثير). إذا كان غلاف الفيديو مفعّلاً فسيُعرض فوقها وتتوقف الخلفية مؤقتاً.';
  @override String get settingsTopAlbumsSection => 'أفضل الألبومات';
  @override String get dashRecentPlaysLabel => 'التشغيلات الأخيرة';
  @override String get dashStatCardsSectionLabel => 'بطاقات الإحصائيات';
  @override String get dashStatCardsHeading => 'بطاقات الإحصائيات';
  @override String get dashStatCardsSub => 'اختر ورتّب البطاقات المعروضة في قسم الإحصائيات.';
  @override String get settingsDashboardChartSection => 'رسم لوحة التحكم البياني';
  @override String get dashChartCalendarLabel => 'تقويم الاستماع';
  @override String get dashChartMonthlyLabel => 'أعمدة شهرية';
  @override String get settingsDisplayNameSection => 'اسم مخصص';
  @override String get settingsDisplayNameLabel => 'كيف نناديك؟';
  @override String get settingsDisplayNameHint => 'مثال: Noham — اتركه فارغًا لاستخدام اسم الحساب';
  @override String get newsSearchHint => 'البحث في الأخبار…';
  @override String get aboutOpenSourceLibs => 'مكتبات مفتوحة المصدر';
  @override String get aboutOpenSourceLibsSub => 'جميع حزم Flutter المستخدمة لبناء التطبيق.';
  @override String get aboutLicenseSection => 'الرخصة';
  @override String get aboutLicenseText => 'هذا المشروع منشور بموجب رخصة GNU GPL v3: يمكنك استخدامه وتعديله وإعادة توزيعه بحرية، بشرط أن تبقى الأعمال المشتقة مفتوحة المصدر بالرخصة نفسها مع ذكر اسمي.';
  @override String get aboutLicenseLink => 'عرض الرخصة الكاملة';
  @override String get languageAiNote => 'تم إنشاء الترجمات بواسطة الذكاء الاصطناعي وقد تحتوي على أخطاء.';
  @override String get aboutAiDevNote => 'استُخدم الذكاء الاصطناعي أيضًا في تطوير هذا التطبيق.';
  @override String get notifWorkManagerInfo => 'تعمل الإشعارات في الخلفية عبر WorkManager. لا حاجة لفتح التطبيق. يلزم اتصال بالإنترنت.';
  @override String get notifIntervalTitle => 'كل X من التشغيلات';
  @override String get notifIntervalSubtitle => 'احصل على إشعار كلما أضفت عددًا محددًا من scrobbles';
  @override String get notifRecapsSection => 'ملخصات الاستماع';
  @override String get notifDailyRecapSubtitle => 'عدد التشغيلات + أفضل فنان لليوم';
  @override String get notifWeeklyRecapSubtitle => 'عدد التشغيلات + أفضل فنان للأسبوع';
  @override String get notifNewsSection => 'الأخبار';
  @override String get notifSyncSection => 'المزامنة';
  @override String get notifSyncTitle => 'إشعارات المزامنة';
  @override String get notifSyncSubtitle => 'تنبيه عند انتهاء مزامنة السجل';
  @override String get notifSyncDetailTitle => 'تفاصيل التقدم';
  @override String get notifSyncDetailSubtitle => 'عرض التقدم المباشر (السنة الحالية، العداد) أثناء المزامنة';
  @override String get notifNewsSubtitle => 'تلقَّ إشعارات حول الميزات الجديدة والإصلاحات والإعلانات';
  @override String get notifBadgeOnDashboard => 'شارة على الشاشة الرئيسية';
  @override String get notifBadgeSubtitle => 'يعرض نقطة على جرس الأخبار عند وجود إعلانات لم تقرأها';
  @override String get notifTestLabel => 'اختبار';
  @override String get notifPermissionDisabledTitle => 'الإشعارات معطّلة';
  @override String get notifPermissionDisabledBody => 'اسمح بالإشعارات في إعدادات النظام ليتمكن LastStats من إرسال الملخصات والإنجازات والأخبار إليك.';
  @override String get notifGrantPermission => 'منح الإذن';
  @override String get notifThresholdIntro => 'ستتلقى إشعارًا خاصًا عند كل محطة من هذه المحطات:';
  @override String get notifIntervalDescription => 'ستتلقى إشعارًا كلما وصلت إلى X من scrobbles الجديدة';
  @override String get notifCustomValueLabel => 'قيمة مخصصة';
  @override String get notifTimeNotifyAt => 'الإشعار في الساعة';
  @override String get notifDayOfWeek => 'يوم الأسبوع';
  @override String get notifSendTest => 'إرسال إشعار تجريبي';
  @override String get notifSentCheckBar => 'تحقق من شريط الإشعارات!';
  @override String get notifMakeSureWorks => 'تحقّق من أن الإشعارات تعمل بشكل صحيح على هاتفك.';
  @override String get notifSentBang => 'تم الإرسال!';
  @override String get notifSendButton => 'إرسال';
  @override String get apVisualStyle => 'النمط المرئي';
  @override String get apStyleDefault => 'افتراضي';
  @override String get apNothingAccentLabel => 'التمييز';
  @override String get apNothingClassic => 'كلاسيكي';
  @override String get apRedOnlyDesc => 'أحمر فقط';
  @override String get apNothingMixed => 'مختلط';
  @override String get apRedYellowDesc => 'لمسات حمراء وصفراء';
  @override String get apNothingActiveBanner => 'نمط Nothing OS مفعّل. التمييز واللون الديناميكي ولون الموسيقى معطّلة.';
  @override String get apNothingOledInherent => 'الوضع الداكن في Nothing هو أسود OLED بطبيعته. مفتاح OLED غير ضروري.';
  @override String get apOledTitle => 'سمة الأسود OLED';
  @override String get apOledBuiltIntoNothing => 'مدمج في الوضع الداكن لـ Nothing';
  @override String get apOledPureBlack => 'خلفيات سوداء نقية عند تفعيل الوضع الداكن';
  @override String get apCustomColorTooltip => 'لون مخصص';
  @override String get apColorWhenNothingPlays => 'اللون عند عدم تشغيل أي شيء';
  @override String get apColorWhenNothingPlaysSub => 'التمييز المستخدم طالما لا يُسجَّل أي مقطع';
  @override String get apKeepLastArtworkTitle => 'الاحتفاظ بآخر لون غلاف';
  @override String get apKeepLastArtworkSub => 'الاحتفاظ بآخر لون غلاف بدلًا من إعادة الضبط عند عدم تشغيل أي شيء';
  @override String get apDetailPagesSection => 'صفحات التفاصيل';
  @override String get apArtworkColorTheme => 'سمة لون الغلاف';
  @override String get apArtworkColorThemeSub => 'تُكيّف صفحات التفاصيل ألوانها مع اللون السائد في الغلاف';
  @override String get apNavBarSection => 'شريط التنقل';
  @override String get apShowTabLabels => 'إظهار تسميات التبويبات';
  @override String get apShowTabLabelsSub => 'عرض أسماء التبويبات أسفل الأيقونات في الشريط السفلي';
  @override String get apInteractionsSection => 'التفاعلات';
  @override String get apHapticFeedbackSub => 'اهتزازات عند اللمس والاختيار والإيماءات';
  @override String get acctRemoveTitle => 'إزالة الحساب؟';
  @override String get acctRemoveAction => 'إزالة';
  @override String get acctAlreadyAddedOrFull => 'هذا الحساب مضاف بالفعل أو القائمة ممتلئة.';
  @override String get acctLogoutAllBody => 'ستتم إزالة كل الحسابات. ستعود إلى شاشة الإعداد.';
  @override String get acctActive => 'نشط';
  @override String get acctTapSwitchToActivate => 'اضغط "تبديل" للتفعيل';
  @override String get acctSwitch => 'تبديل';
  @override String get acctAddAnAccount => 'إضافة حساب';
  @override String get acctApiKeyInfo => 'يمكن لكل حساب استخدام مفتاح API مختلف أو نفس المفتاح. يمكنك إيجاد مفتاح API الخاص بك على last.fm/api/accounts.';
  @override String get acctLastfmProfileSection => 'ملف Last.fm الشخصي';
  @override String get acctViewOnLastfm => 'عرض على Last.fm';
  @override String get acctDangerZone => 'منطقة الخطر';
  @override String get acctLogoutAllSub => 'إزالة كل الحسابات والعودة إلى شاشة الإعداد.';
  @override String get acctUsernameRequired => 'اسم المستخدم مطلوب.';
  @override String get acctApiKeyRequired => 'مفتاح API مطلوب.';
  @override String get acctUsernameLabel => 'اسم مستخدم Last.fm';
  @override String get acctSameApiKey => 'نفس مفتاح API الخاص بالحساب النشط';
  @override String get acctApiKeyLabel => 'مفتاح API';
  @override String get acctAdd => 'إضافة';
  @override String get languageChangeNote => 'تتغير اللغة فورًا في كامل التطبيق.';
  @override String get dashTotalScrobblesLabel => 'إجمالي التشغيلات';
  @override String get dashMemberSinceLabel => 'عضو منذ';
  @override String get dashCountryLabel => 'الدولة';
  @override String get dashArtistWeekLabel => 'الفنان رقم 1 (الأسبوع)';
  @override String get dashAlbumWeekLabel => 'الألبوم رقم 1 (الأسبوع)';
  @override String get dashTrackWeekLabel => 'المقطع رقم 1 (الأسبوع)';
  @override String get dashUniqueArtistsLabel => 'فنانون فريدون';
  @override String get dashUniqueTracksLabel => 'مقاطع فريدة';
  @override String get dashUniqueAlbumsLabel => 'ألبومات فريدة';
  @override String get dashThisWeekLabel => 'هذا الأسبوع';
  @override String get dashDayUnitShort => 'ي';
  @override String get setupEnableFavorites      => 'تفعيل المفضلة (اختياري)';
  @override String get setupFavoritesExplain     => 'يتيح المفتاح السري للتطبيق إضافة أغنية إلى المفضلة أو إزالتها مباشرةً في حسابك على Last.fm.';
  @override String get setupSecretKeyLabel       => 'المفتاح السري لـ Last.fm';
  @override String get favConnectInvalidSecret   => 'يجب أن يتكون المفتاح السري من 32 حرفًا.';
  @override String get favConnectDialogTitle     => 'تفويض المفضلة';
  @override String get favConnectDialogBody      => 'فوّض التطبيق في صفحة Last.fm المفتوحة في المتصفح، ثم عد إلى هنا للتأكيد.';
  @override String get favConnectDialogConfirm   => 'لقد قمت بالتفويض';
  @override String get favConnectSuccess         => 'تم تفعيل المفضلة بنجاح!';
  @override String get favConnectError           => 'تعذّر تفعيل المفضلة. تأكّد من صحة المفتاح السري ومن أنك منحت LastStats الإذن على Last.fm، ثم حاول مجددًا.';
  @override String get acctApiKeysSection        => 'مفاتيح API';
  @override String get acctSecretKeyLabel        => 'المفتاح السري';
  @override String get acctSecretKeyNotSet       => 'غير محدد';
  @override String get acctFavoritesExplain      => 'المفتاح السري يتيح إضافة أو إزالة المقطوعات من المفضلة مباشرة على Last.fm.';
  @override String get acctConnectFavorites      => 'تفعيل المفضلة';
  @override String get acctDisconnectFavorites   => 'إلغاء تفعيل المفضلة';
  @override String get settingsFavoritesSection    => 'المفضلة';
  @override String get settingsFavoritesSectionSub => 'يعرض عدد المفضلة في الإحصائيات';
  @override String get settingsFavoritesNeedsKey   => 'أضف المفتاح السري في الحساب للتفعيل';
  @override String get favSectionTitle           => 'المفضلة';
  @override String get commonSeeMore             => 'عرض المزيد';
  @override String get favPageTitle              => 'مفضلتي';
  @override String get favSearchHint             => 'ابحث عن مقطوعة أو فنان';
  @override String get favEmpty                  => 'لا توجد مفضلات بعد. اضغط على القلب في أي مقطوعة لإضافتها.';
  @override String get settingsLovedBadgeTitle => 'شارة قلب مميّزة بشكل خفيف';
  @override String get settingsLovedBadgeSub   => 'تعرض قلبًا صغيرًا على المقطوعات المفضلة في الاستماع الأخير والسجل والبحث';
  @override String get favSortRecent   => 'الأحدث';
  @override String get favSortOldest   => 'الأقدم';
  @override String get favSortArtistAz => 'الفنان أ-ي';
  @override String get favSortTitleAz  => 'العنوان أ-ي';
  @override String get favFolderSortCustom => 'يدوي';
  @override String get favFoldersAll => 'الكل';
  @override String get favFolderNew => 'مجلد جديد';
  @override String get favFolderNamePlaceholder => 'اسم المجلد';
  @override String get favFolderCustomEmojiTitle => 'اختر رمزًا تعبيريًا';
  @override String get favFolderCustomEmojiHelper => 'رمز تعبيري واحد فقط، بلا نص.';
  @override String get favFolderDescPlaceholder => 'الوصف (اختياري)';
  @override String get favFolderRecentlyPlayed => 'استُمع إليها مؤخرًا';
  @override String get favFolderCreate => 'إنشاء';
  @override String get favFolderEdit => 'تعديل المجلد';
  @override String get favFolderDelete => 'حذف';
  @override String get favFolderDeleteConfirm => 'حذف هذا المجلد؟ لن يتم تصنيف المقاطع فيه بعد الآن.';
  @override String get favFolderAssignTitle => 'إضافة إلى مجلد';
  @override String get favFolderEmoji => 'الرموز التعبيرية';
  @override String get favFolderColor => 'اللون';
  @override String get favFolderSave => 'حفظ';
  @override String get favFolderEmpty => 'هذا المجلد فارغ. اضغط مطولًا على القلب في أي مقطوعة لإضافتها هنا.';
  @override String get rankingsWholeYear       => 'طوال العام';
  @override String get chartsExportGeneratedOn => 'أُنشئ في';
  @override String get faqQ1 => 'هل يقوم LastStats بتسجيل استماعي (scrobble) لموسيقاي؟';
  @override String get faqA1 => DataSource.lb ? 'لا. LastStats هو تطبيق لعرض البيانات: يعرض السكروبلات المسجلة بالفعل في حسابك على ListenBrainz، لكنه لا يسجل أي شيء بنفسه.\n\nلتسجيل موسيقاك تلقائياً، استخدم تطبيقًا مخصصًا مثل Pano Scrobbler (متوفر على أندرويد).' : 'لا. LastStats هو تطبيق لعرض البيانات: يعرض السكروبلات المسجلة بالفعل في حسابك على Last.fm، لكنه لا يسجل أي شيء بنفسه.\n\nلتسجيل موسيقاك تلقائياً، استخدم تطبيقًا مخصصًا مثل Pano Scrobbler (متوفر على أندرويد).';
  @override String get faqQ3 => 'هل يعمل التطبيق على macOS أو منصات أخرى؟';
  @override String get faqA3 => 'يتم تطوير واختبار LastStats على أندرويد. الأداء على المنصات الأخرى (macOS، Windows، Linux...) غير متحقق منه، قد تحدث أخطاء أو سلوك غير متوقع.';
  @override String get faqQ4 => 'هل LastStats مفتوح المصدر؟';
  @override String get faqA4 => 'نعم! الكود المصدري متاح بحرية على GitHub. المشروع مستقل، صُنع بشغف من قبل SanoBld. لا تتردد في المساهمة أو الإبلاغ عن الأخطاء أو ترك نجمة ⭐.';
  @override String get faqQ5 => 'أين يتم تخزين بياناتي؟';
  @override String get faqA5 => DataSource.lb ? 'على جهازك فقط. لا يمتلك LastStats أي خادم: يتم تخزين السكروبلات مؤقتًا محليًا للوصول السريع، وتبقى بيانات اعتماد ListenBrainz مخزّنة محليًا أيضًا. لا يتم إرسال أي شيء إلى أي جهة سوى واجهة برمجة تطبيقات ListenBrainz الرسمية.' : 'على جهازك فقط. لا يمتلك LastStats أي خادم: يتم تخزين السكروبلات مؤقتًا محليًا للوصول السريع، وتبقى بيانات اعتماد Last.fm مخزّنة محليًا أيضًا. لا يتم إرسال أي شيء إلى أي جهة سوى واجهة برمجة تطبيقات Last.fm الرسمية.';
  @override String get faqQ6 => 'كيف أُفعّل المفضلة؟';
  @override String get faqA6 => 'مع Last.fm، افتحوا الإعدادات > الحساب وأدخلوا المفتاح السري (يوجد بجوار مفتاح API في last.fm/api/accounts). ومع ListenBrainz لا حاجة إلى إضافة أي شيء: يكفي الرمز. وبعد الاتصال يمكنكم إضافة المقاطع إلى المفضلة مباشرة من التطبيق.';
  @override String get faqQ7 => '\u0645\u0627 \u0647\u0648 \u0627\u0644\u0640\'scrobble\'\u061f';
  @override String get faqA7 => DataSource.lb ? '\u0627\u0644\u0640scrobble \u0647\u0648 \u0645\u0642\u0637\u0648\u0639\u0629 \u064a\u062a\u0645 \u062a\u0633\u062c\u064a\u0644\u0647\u0627 \u0643\u0645\u0634\u063a\u0648\u0644\u0629 \u0641\u064a \u062d\u0633\u0627\u0628\u0643 \u0639\u0644\u0649 ListenBrainz \u2014 \u0625\u0646\u0647 \u0627\u0644\u0645\u0635\u0637\u0644\u062d \u0627\u0644\u0631\u0633\u0645\u064a \u0644\u0640 ListenBrainz \u0644\u0640 \u0627\u0633\u062a\u0645\u0627\u0639 \u0648\u0627\u062d\u062f \u0645\u062d\u062a\u0633\u0628. \u062c\u0645\u064a\u0639 \u0625\u062d\u0635\u0627\u0626\u064a\u0627\u062a\u0643 (\u0623\u0641\u0636\u0644 \u0627\u0644\u0641\u0646\u0627\u0646\u064a\u0646\u060c \u0627\u0644\u0625\u062d\u0635\u0627\u0626\u064a\u0627\u062a...) \u0645\u0628\u0646\u064a\u0629 \u0639\u0644\u064a\u0647.' : '\u0627\u0644\u0640scrobble \u0647\u0648 \u0645\u0642\u0637\u0648\u0639\u0629 \u064a\u062a\u0645 \u062a\u0633\u062c\u064a\u0644\u0647\u0627 \u0643\u0645\u0634\u063a\u0648\u0644\u0629 \u0641\u064a \u062d\u0633\u0627\u0628\u0643 \u0639\u0644\u0649 Last.fm \u2014 \u0625\u0646\u0647 \u0627\u0644\u0645\u0635\u0637\u0644\u062d \u0627\u0644\u0631\u0633\u0645\u064a \u0644\u0640 Last.fm \u0644\u0640 \u0627\u0633\u062a\u0645\u0627\u0639 \u0648\u0627\u062d\u062f \u0645\u062d\u062a\u0633\u0628. \u062c\u0645\u064a\u0639 \u0625\u062d\u0635\u0627\u0626\u064a\u0627\u062a\u0643 (\u0623\u0641\u0636\u0644 \u0627\u0644\u0641\u0646\u0627\u0646\u064a\u0646\u060c \u0627\u0644\u0625\u062d\u0635\u0627\u0626\u064a\u0627\u062a...) \u0645\u0628\u0646\u064a\u0629 \u0639\u0644\u064a\u0647.';
  @override String get faqQ8 => '\u0643\u064a\u0641 \u064a\u0639\u0645\u0644 \u0646\u0638\u0627\u0645 \u0627\u0644\u0645\u0633\u062a\u0648\u064a\u0627\u062a \u0648\u0627\u0644\u0625\u0646\u062c\u0627\u0632\u0627\u062a\u061f';
  @override String get faqA8 => '\u064a\u0631\u062a\u0641\u0639 \u0645\u0633\u062a\u0648\u0649 \u062d\u0633\u0627\u0628\u0643 \u0645\u0639 \u0625\u062c\u0645\u0627\u0644\u064a \u0627\u0644\u0640scrobbles (\u0644\u0627 \u064a\u0648\u062c\u062f \u0645\u0633\u062a\u0648\u0649 \u0623\u0642\u0635\u0649). \u062a\u0638\u0647\u0631 \u0627\u0644\u0628\u0637\u0627\u0642\u0627\u062a \u0623\u064a\u0636\u064b\u0627 \u0625\u0637\u0627\u0631\u064b\u0627 (\u0628\u0631\u0648\u0646\u0632\u064a \u2192 \u0645\u062a\u0639\u062f\u062f \u0627\u0644\u0623\u0644\u0648\u0627\u0646) \u062d\u0633\u0628 \u0639\u062f\u062f \u0645\u0631\u0627\u062a \u0627\u0644\u0627\u0633\u062a\u0645\u0627\u0639 \u0644\u0630\u0644\u0643 \u0627\u0644\u0641\u0646\u0627\u0646/\u0627\u0644\u0645\u0642\u0637\u0648\u0639\u0629/\u0627\u0644\u0623\u0644\u0628\u0648\u0645. \u064a\u0643\u0644 \u0634\u064a\u0623 \u064a\u064f\u062d\u0633\u0628 \u062a\u0644\u0642\u0627\u0626\u064a\u064b\u0627 \u0645\u0646 \u0627\u0644\u0625\u062d\u0635\u0627\u0626\u064a\u0627\u062a \u0627\u0644\u0645\u062e\u0632\u0651\u0646\u0629 \u0645\u062d\u0644\u064a\u064b\u0627 \u0628\u0627\u0644\u0641\u0639\u0644\u060c \u0628\u062f\u0648\u0646 \u0623\u064a \u0637\u0644\u0628\u0627\u062a \u0634\u0628\u0643\u0629 \u0625\u0636\u0627\u0641\u064a\u0629.';
  @override String get faqQ9 => 'كيف يعمل وضع توفير الطاقة؟';
  @override String get faqA9 => 'يقلّل وضع توفير الطاقة نشاط التطبيق للحفاظ على البطارية: يتم إيقاف تأثير الإزاحة عند إمالة الجهاز، ويُحدّ معدل تحديث الشاشة بحوالي 60 هرتز، وتصبح التحديثات في الخلفية أقل تكرارًا، وتتوقف الأغلفة المتحركة ولمعان الشارات مؤقتًا. تحتفظ الصور وعمليات التصدير وبطاقات المشاركة بجودتها الكاملة.\n\nيمكنك إبقاؤه مفعّلًا دائمًا، أو جعله يتبع وضع توفير الطاقة في هاتفك، أو تفعيله عند انخفاض البطارية عن مستوى تختاره. ستجده في الإعدادات > توفير البطارية.';
  @override String get faqQ10 => 'كيف أنسخ بياناتي احتياطيًا أو أستعيدها؟';
  @override String get faqA10 => 'افتحوا الإعدادات > النسخ الاحتياطي. يمكنكم تصدير ملف نسخة احتياطية (مع مفتاح Last.fm أو رمز ListenBrainz أو بدونهما) ثم استيراده لاحقًا أو على جهاز آخر.';
  @override String get faqQ11 => 'هل يعمل التطبيق دون اتصال بالإنترنت؟';
  @override String get faqA11 => 'نعم، إلى حد ما. تبقى الإحصائيات المحمّلة مسبقًا متاحة دون اتصال بفضل التخزين المؤقت المحلي، لكن الاتصال ضروري لجلب تشغيلات جديدة.';
  @override String get faqQ12 => 'هل يمكنني تغيير الحساب أو الخدمة؟';
  @override String get faqA12 => 'نعم. من الإعدادات > الحساب سجّلوا الخروج ثم سجّلوا الدخول باسم مستخدم آخر، أو اختاروا الخدمة الأخرى (Last.fm أو ListenBrainz) في شاشة تسجيل الدخول. تُعاد تهيئة الذاكرة المؤقتة المحلية تلقائيًا حتى لا تختلط البيانات.';
  @override String get faqQ13 => 'كيف أضبط الإشعارات؟';
  @override String get faqA13 => 'من الإعدادات > الإشعارات يمكنك تفعيل تنبيه عند اكتمال المزامنة، واختيار عدد مرات ظهور التنبيهات، أو إيقاف الإشعارات تمامًا.';
  @override String get faqQ14 => 'الصور مفقودة أو تحمّل بلا نهاية. ماذا أفعل؟';
  @override String get faqA14 => 'امسح الذاكرة المؤقتة داخل التطبيق (الإعدادات > الذاكرة المؤقتة) ثم في أندرويد (الإعدادات > التطبيقات > LastStats > التخزين > مسح الذاكرة المؤقتة). إذا بقيت الصور مفقودة، انسخ بياناتك احتياطيًا (الإعدادات > النسخ الاحتياطي) ثم احذف التطبيق وأعد تثبيته واستعد النسخة.';
  @override String get settingsPlatformDisabledByShowAll => 'معطّل: يتم عرض جميع الروابط بالفعل.';
  @override String get commonInDevelopment => 'قيد التطوير';
  @override String get commonSeeLess => 'عرض أقل';
  @override String get commonShare => 'مشاركة';
  @override String get newsCustomDate => 'تاريخ مخصص';
  @override String get aboutShortcuts => 'اختصارات لوحة المفاتيح';
  @override String get aboutShortcutsSub => 'متاحة على الكمبيوتر / الشاشة الكبيرة';
  @override String get shortcutSwitchTabs => 'التبديل بين الأقسام';
  @override String get shortcutSearch => 'بحث';
  @override String get shortcutClose => 'إغلاق الصفحة';
  @override String get shortcutRefresh => 'تحديث';
  @override String get aboutDiscord => 'انضم إلى Discord';
  @override String get aboutDiscordSub => 'دردشة واقتراحات وإعلانات مباشرة';

  @override String globalListeners(String count) => '$count مستمع حول العالم';
  @override String historyScrobbles(int n) => '$n تشغيلة';
  @override String historyArtistsCount(int n) => '$n فنان';
  @override String historyAlbumsCount(int n) => '$n ألبوم';
  @override List<String> get months => const ['', 'ينا', 'فبر', 'مار', 'أبر', 'ماي', 'يون', 'يول', 'أغس', 'سبت', 'أكت', 'نوف', 'ديس'];
  @override String dayLabel(DateTime d) {
    const days = ['الاثنين','الثلاثاء','الأربعاء','الخميس','الجمعة','السبت','الأحد'];
    const months = ['','يناير','فبراير','مارس','أبريل','مايو','يونيو','يوليو','أغسطس','سبتمبر','أكتوبر','نوفمبر','ديسمبر'];
    return '${days[d.weekday - 1]}، ${d.day} ${months[d.month]} ${d.year}';
  }
  @override String memberSince(String date) => 'عضو منذ $date';
  @override String settingsUpdateAvailable(String v) => 'الإصدار v$v متاح';
  @override String settingsUpdateBanner(String v) => 'تحديث v$v';
  @override String setupWelcome(String username) => 'مرحبًا، $username!';
  @override String setupScrobblesToImport(String c) => '$c تشغيلة للاستيراد';
  @override String dashUpdateTitle(String version, bool isBeta) =>
      'تحديث ${isBeta ? "تجريبي" : "جديد"}: v$version';
  @override String newsItemsCount(int n) => '$n عنصر';
  @override String syncFrequencyHours(int h) => 'كل $h ساعة';
  @override String syncNewScrobblesFound(int n) => n == 0 ? 'لا توجد تشغيلات جديدة' : 'تم العثور على $n تشغيلة جديدة';
  @override String updatesPublishedOn(String date) => 'نُشر في $date';
  @override String fallbackWillShow(String detail) => 'سيُعرض: $detail';
  @override String acctRemoveBody(String username) => 'إزالة @$username من حساباتك؟';
  @override String acctAddedSuccess(String username) => 'تمت إضافة @$username بنجاح.';
  @override String acctMyAccounts(int count, int max) => 'حساباتي ($count/$max)';
  @override String acctSlotsRemaining(int n) => 'متبقٍ $n مكان';
  @override String acctMaxReached(int max) => 'تم الوصول إلى الحد الأقصى وهو $max حسابات.';
  @override List<String> get weekdaysShort => const ['اث', 'ثل', 'أرب', 'خم', 'جم', 'سبت', 'أحد'];
  @override List<String> get weekdaysNarrow => const ['ن', 'ث', 'ر', 'خ', 'ج', 'س', 'ح'];
  @override String get weekAbbrev => 'أ';
  @override List<String> get notifThresholdMessages => const [
    'أول 1000 تشغيلة لك. الرحلة تبدأ. 🎵',
    'وصلت إلى خمس خانات! 🎉',
    'أنت مدمن موسيقى حقيقي. 🔥',
    'مليون تشغيلة. هذا أسطوري. 🎸',
  ];
  @override String get achvTitle => 'الإنجازات';
  @override String achvUnlocked(int unlocked, int total) => '$unlocked / $total مفتوح';
  @override String get achvCatListening => 'الاستماع';
  @override String get achvCatArtists => 'الفنانون';
  @override String get achvCatAlbums => 'الألبومات';
  @override String get achvCatLoyalty => 'الولاء';
  @override String get achvDescListening => 'إجمالي التشغيلات لكل الفنانين.';
  @override String get achvDescArtists => 'عدد الفنانين المختلفين الذين استمعت إليهم مرة واحدة على الأقل.';
  @override String get achvDescAlbums => 'عدد الألبومات المختلفة التي استمعت إليها مرة واحدة على الأقل.';
  @override String get achvDescLoyalty => DataSource.lb ? 'مدة وجود حساب ListenBrainz.' : 'مدة وجود حساب Last.fm.';
  @override String get achvCatTracks => 'المقاطع';
  @override String get achvDescTracks => 'عدد المقاطع المختلفة التي استمعت إليها.';
  @override String get achvCatPace => 'الوتيرة';
  @override String get achvDescPace => 'متوسط التشغيلات أسبوعياً.';
  @override String get achvCatStreak => 'التتابع';
  @override String get achvDescStreak => 'أطول سلسلة أيام متتالية بها استماع واحد على الأقل.';
  @override String get achvCatMarathon => 'الماراثون';
  @override String get achvDescMarathon => 'أكبر عدد من الاستماعات في يوم واحد.';
  @override String get achvCatSocial => 'اجتماعي';
  @override String get achvDescSocial => 'عدد الأصدقاء أو الملفات الشخصية المضافة.';
  @override String get achvCatComparisons => 'المقارنات';
  @override String get achvDescComparisons => 'عدد مقارنات الذوق الموسيقي التي تم إجراؤها.';
  @override String get achvUnlockedBadge => 'مفتوح';
  @override String get achvLockedBadge => 'مقفل';
  @override String get dashRecap => 'ملخص';
  @override String get recapDay => 'اليوم';
  @override String get recapWeek => 'هذا الأسبوع';
  @override String get recapMonth => 'هذا الشهر';
  @override String get recapScrobbles => 'عمليات استماع';
  @override String get recapArtists => 'الفنانون';
  @override String get recapTracks => 'المقاطع';
  @override String get recapTopArtist => 'أفضل فنان';
  @override String get recapTopTrack => 'أفضل مقطع';
  @override String get recapTopAlbum => 'أفضل ألبوم';
  @override String get recapAvgDay => 'المعدل/يوم';
  @override String get recapNoData => 'لا توجد عمليات استماع لهذه الفترة.';
  @override String get recapSeeFull => 'عرض الملخص الكامل';
  @override String get recapTop10 => 'أفضل 10';

  // ── Discover filters ─────────────────────────────────────────────────────
  @override String get discoverSmartTitle => 'الفلتر الأنسب أولاً';
  @override String get discoverSmartSub => 'حسب الوقت واليوم وما تستخدمه أكثر';
  @override String get discoverForYou => 'لك';
  @override String get discoverGlobalTrends => 'الاتجاهات العالمية';
  @override String get discoverSrcForyou => 'مزيجك';
  @override String get discoverSrcOnthisday => 'في مثل هذا اليوم';
  @override String get discoverSrcFresh => 'هذا الشهر';
  @override String get discoverSrcGenre => 'أنواعك الموسيقية';
  @override String get discoverSrcDeeper => 'جواهر مخفية';
  @override String get discoverSrcForgotten => 'منسيّة';
  @override String get discoverSrcAlbums => 'ألبومات';
  @override String get discoverSrcCountry => 'بلدك';
  @override String get discoverTracks => 'المقطوعات';
  @override String get discoverArtists => 'الفنانون';
  @override String get discoverWeek => 'أسبوع';
  @override String get discoverMonth => 'شهر';
  @override String get discoverYear => 'سنة';
  @override String get discoverNothing => 'لا يوجد شيء لعرضه الآن';
  @override String discoverLike(String names) => 'مثل $names';
  @override String get dashReorderSections => 'تغيير ترتيب الأقسام';
  @override String get dashInfiniteTitle => 'تمرير لا نهائي';
  @override String get dashInfiniteSub => 'يتكرر قسم الاكتشاف ويواصل اقتراح المزيد';
  @override String get dashDiscoverTitle => 'اكتشف';
  @override String get dashDiscoverSub => 'أفكار موسيقية للتصفح بالسحب';
  @override String get dashSortButton => 'ترتيب';
  @override String get dashSortDone => 'تم';
  @override String get dashSortHint => 'اسحب لتغيير الترتيب';
  @override String get dashSortSmartNote => 'الترتيب الذكي مفعّل، لذا قد يتغير هذا الترتيب حسب الوقت.';
  @override String get dashSeparateRow => 'في صف خاص به';
  @override String dashFiltersOf(String group) => 'فلاتر «$group»';
  @override String get apShapeSingle => 'شكل واحد فقط';
  @override String get mvSource => 'مصدر الفيديو';
  @override String get mvSrcAuto => 'تلقائي (Apple Music ثم YouTube)';
  @override String get mvSrcApple => 'Apple Music فقط';
  @override String get mvSrcYt => 'YouTube فقط (المقاطع)';
  @override String get mvQualityT => 'جودة الفيديو';
  @override String get mvQAuto => 'تلقائي';
  @override String get mvQLow => 'توفير (360p)';
  @override String get mvTypesT => 'عرض الفيديو لـ';
  @override String get mvTracks => 'المقاطع';
  @override String get mvAlbums => 'الألبومات';
  @override String get mvArtists => 'الفنانون';
  @override String get mvModeT => 'الوضع';
  @override String get mvModeBest => 'موصى به';
  @override String get mvModeSaver => 'توفير';
  @override String get mvModeMax => 'أعلى جودة';
  @override String get mvModeCustom => 'مخصص';
  @override String get mvSrcYtFirst => 'YouTube ثم Apple Music';

  // ── API tab ──
  @override String get apiTitle => 'API';
  @override String get apiCardSub => 'الخدمات المستخدمة والحصص والاستهلاك';
  @override String get apiSumToday => 'طلبات اليوم';
  @override String get apiSumErrors => 'أخطاء';
  @override String get apiSumLimited => 'مقيّدة';
  @override String get apiIntro => 'العدادات خاصة بهذا الجهاز فقط. يطبّق المزوّدون حدودهم لكل عنوان IP، لذا تُحتسب التطبيقات الأخرى على الشبكة نفسها أيضًا. يبطئ التطبيق الطلبات أو يتخطاها تلقائيًا للبقاء ضمن هذه الحدود.';
  @override String get apiCatListening => 'بيانات الاستماع';
  @override String get apiCatMetadata => 'بيانات الموسيقى الوصفية';
  @override String get apiCatArtwork => 'الأغلفة';
  @override String get apiCatLyrics => 'الكلمات';
  @override String get apiCatTranslate => 'الترجمة';
  @override String get apiCatUpdates => 'التحديثات والأخبار';
  @override String get apiCatOther => 'تنزيلات الصور';
  @override String get apiStatusIdle => 'لم تُستخدم بعد';
  @override String get apiStatusOk => 'جيد';
  @override String get apiStatusNear => 'قريب من الحد';
  @override String get apiStatusPaused => 'متوقف مؤقتًا';
  @override String get apiProviderLimit => 'حد المزوّد';
  @override String get apiNoLimit => 'غير منشور';
  @override String get apiAppCeiling => 'سقف التطبيق';
  @override String apiLimitPer(int n, String win) => '$n طلبات / $win';
  @override String get apiWinSecond => 'ثانية';
  @override String get apiWinMinute => 'دقيقة';
  @override String get apiWinHour => 'ساعة';
  @override String apiWinSeconds(int s) => '$s ثانية';
  @override String get apiWindowUsage => 'النافذة الحالية';
  @override String get apiRemaining => 'المتبقي';
  @override String apiResetsIn(String t) => 'إعادة الضبط خلال $t';
  @override String apiPausedFor(String t) => 'متوقف $t بعد رد بتجاوز الحد';
  @override String get apiToday => 'اليوم';
  @override String get apiLastHour => 'آخر ساعة';
  @override String get apiTotal => 'الإجمالي';
  @override String get apiRateLimited => 'ردود تجاوز الحد';
  @override String get apiSkipped => 'تخطاها التطبيق';
  @override String get apiLastCall => 'آخر استدعاء';
  @override String get apiNever => 'أبدًا';
  @override String get apiNoKey => 'لا يحتاج مفتاح API';
  @override String get apiSharedKey => 'مفتاح اختبار عام مشترك (الخطة المجانية)';
  @override String get apiUnofficial => 'نقطة وصول غير رسمية: لا حصة مضمونة وقد تتغير أو تُحظر دون إشعار.';
  @override String get apiKeyInUse => 'المفتاح المستخدم';
  @override String get apiOwnKey => 'مفتاح Last.fm الخاص بك';
  @override String apiBuiltinKey(int n, int total) => 'المفتاح المدمج $n من $total';
  @override String get apiBackupOn => 'المفتاح الاحتياطي: مفعّل';
  @override String get apiBackupOff => 'المفتاح الاحتياطي: معطّل';
  @override String get apiPerKey => 'الطلبات لكل مفتاح (اليوم / الإجمالي)';
  @override String get apiLastfmNote => 'لا ينشر Last.fm رقمًا: يرد بالخطأ 29 عندما يرسل عنوان IP طلبات كثيرة، وتمنع شروطه التحايل على ذلك. المعتاد نحو 5 طلبات في الثانية لكل IP، ويبقى التطبيق دون 4.';
  @override String get apiStorageTitle => DataSource.lb ? 'بيانات ListenBrainz المخزّنة' : 'بيانات Last.fm المخزّنة';
  @override String apiStorageValue(String used, String cap) => '$used من $cap المسموح';
  @override String get apiStorageOver => DataSource.lb ? 'تجاوزت حد 100 ميغابايت في شروط واجهة ListenBrainz. امسح سجل الاستماع من التخزين للامتثال.' : 'تجاوزت حد 100 ميغابايت في شروط واجهة Last.fm. امسح سجل الاستماع من التخزين للامتثال.';
  @override String get apiReset => 'إعادة ضبط العدادات';
  @override String get apiLimiter => 'تحديد الطلبات';
  @override String get apiLimiterSub => 'يبطئ الطلبات للبقاء ضمن حدود واجهات API. إيقاف = أسرع بدون انتظار.';
  @override String get apiResetBody => 'ستُعاد جميع عدادات الطلبات إلى الصفر.';
  @override String get apiResetDone => 'تمت إعادة الضبط';
}

// ══════════════════════════════════════════════════════════════════════════
//  Keyed strings (ar) — read through tx('key') / tx('key', {'n': '3'}).
//  Placeholders like {n} are replaced by tx(). Keys must exist in all 10
//  strings_xx.dart files (a missing one falls back to English, then French).
// ══════════════════════════════════════════════════════════════════════════
const Map<String, String> kTxAr = {
  'st_notif_on': 'الإشعارات مفعّلة',
  'st_notif_off': 'الإشعارات غير مفعّلة',
  'st_notif_count': '{n} أنواع مفعّلة',
  'st_notif_perm': 'مطلوب إذن من النظام',
  'st_notif_none': 'لم يتم اختيار أي نوع من الإشعارات',
  'st_sync_on': 'المزامنة التلقائية مفعّلة',
  'st_sync_off': 'المزامنة التلقائية غير مفعّلة',
  'st_sync_on_s': 'تتحدّث بياناتك تلقائيًا.',
  'st_sync_off_s': 'تتحدّث البيانات عند الطلب فقط.',
  'st_bkp_on': 'النسخ الاحتياطي التلقائي مفعّل',
  'st_bkp_off': 'النسخ الاحتياطي التلقائي غير مفعّل',
  'st_bkp_on_s': 'يتم نسخ إعداداتك احتياطيًا تلقائيًا.',
  'st_bkp_off_s': 'فعّلها لكي لا تفقد إعداداتك أبدًا.',
  'st_bkp_next': 'النسخة التالية: {d}',
  'cmp_breakdown': 'ما يجمعكما',
  'cmp_by_artists': 'الفنانون',
  'cmp_by_genres': 'الأنواع',
  'cmp_by_tracks': 'المقاطع',
  'cmp_by_albums': 'الألبومات',
  'eco_on': 'توفير الطاقة مفعّل',
  'eco_off': 'توفير الطاقة غير مفعّل',
  'eco_why_manual': 'مفعّل دائمًا بإعداد منك',
  'eco_why_system': 'وضع توفير البطارية في جهازك مفعّل',
  'eco_why_battery': 'مستوى البطارية {n}%',
  'eco_off_hint': 'اختر أدناه متى يتم التفعيل',
  'eco_trig': 'متى يتم التفعيل',
  'eco_sys_t': 'عند تفعيل توفير البطارية في الجهاز',
  'eco_sys_s': 'يتبع وضع توفير الطاقة المدمج في هاتفك ويتوقف معه.',
  'eco_sys_na': 'غير متاح على هذا الجهاز (لم يتم اكتشاف وضع توفير بطارية للنظام).',
  'eco_chg': 'ما الذي يتغيّر',
  'eco_chg1': 'يتم تعطيل تأثير المنظور عند الإمالة',
  'eco_chg2': 'يُحدّ معدل تحديث الشاشة بحوالي 60 هرتز',
  'eco_chg3': 'تصبح التحديثات في الخلفية أقل تكرارًا',
  'eco_chg4': 'يتم إيقاف الأغلفة المتحركة ولمعان الشارات مؤقتًا',
  'eco_chg_note': 'كل شيء آخر يبقى بجودته الكاملة: الصور والتصدير وبطاقات المشاركة.',
  'lib_section': 'المكتبة',
  'lib_merge_t': 'دمج نسخ الأغنية نفسها',
  'lib_merge_s': 'النسخ المعاد إتقانها والأغاني المنفردة و(feat. …) والإصدارات الفاخرة تُحتسب كأغنية أو ألبوم واحد وتُجمع مرات التشغيل. تبقى الريمكسات والنسخ الحية والموسيقية منفصلة.',
  'lib_split_t': 'فصل التعاونات',
  'lib_split_s': 'يُحتسب «Gims & Damso» لكل من Gims وDamso بدلاً من أن يكون فناناً مستقلاً. تبقى الفرق مثل «Simon & Garfunkel» كما هي.',
  'lib_step_t': 'مكتبتك',
  'lib_step_s': 'اختر كيف يجمع التطبيق مرات استماعك. يمكنك تغيير ذلك في أي وقت من الإعدادات.',
  'bk_dash_t': 'لوحة المعلومات والبدء',
  'bk_dash_s': 'الأقسام والترويسة وبطاقات الإحصاءات والاكتشاف وعلامة البدء',
  'bk_notif_t': 'الإشعارات',
  'bk_notif_s': 'الملخصات والمعالم والأخبار والشارات',
  'bk_lib_t': 'خيارات المكتبة',
  'bk_lib_s': 'دمج النسخ وفصل التعاونات',
  'bk_prof_t': 'الملفات المفضلة',
  'bk_prof_s': 'ملفات Last.fm التي أضفتها إلى المفضلة',
  'about_legal_t': 'المعلومات القانونية',
  'about_legal_site_t': 'الإشعار القانوني والخصوصية',
  'about_legal_site_s': 'الناشر والبيانات المعالَجة والخدمات الخارجية وحقوقك',
  'about_licenses_t': 'تراخيص المصادر المفتوحة',
  'about_licenses_s': 'Flutter وجميع الحزم المستخدمة',
  'about_legal_editor': 'نشر التطبيق Sano Bld، مطوّر مستقل. تواصل معنا عبر Discord أو issues على GitHub.',
  'about_legal_privacy': 'تبقى بياناتك على جهازك ولا نحتفظ بأي نسخة منها. يتصل التطبيق مباشرة بالخدمات المذكورة هنا، وتتلقى كل خدمة على الأقل عنوان IP الخاص بك والطلب (مثل اسم فنان). تُستخدم الكاميرا فقط لمسح رموز QR. التطبيق غير موجّه للأطفال دون 15 عامًا دون موافقة أحد الوالدين.',
  'about_legal_marks': 'LastStats مشروع مستقل وغير تابع لـ Last.fm وSpotify وYouTube وApple وDeezer وTheAudioDB وMusicBrainz وWikipedia وGitHub ولا معتمد منها. الأسماء والشعارات ملك لأصحابها، وكذلك الأغلفة والبيانات الوصفية. نصوص Wikipedia مرخّصة بموجب CC BY-SA.',
  'about_readme_t': 'README ونشاط المشروع',
  'about_readme_s': 'اقرأ README وآخر الالتزامات وسير العمل والإصدار والتنزيلات',
  'fold_show': 'عرض ({n})',
  'fold_hide': 'طيّ',
  'readme_sub': 'المشروع ونشاطه',
  'readme_version': 'الإصدار',
  'readme_downloads': 'التنزيلات',
  'readme_stars': 'النجوم',
  'readme_license': 'الترخيص',
  'readme_commits': 'آخر الالتزامات',
  'readme_workflows': 'آخر عمليات سير العمل',
  'readme_retry': 'إعادة المحاولة',
  'readme_github': 'فتح على GitHub',
  'readme_failed': 'تعذّر التحميل (لا اتصال أو تم بلوغ حد GitHub).',
  'ago_min': 'منذ {n} د',
  'ago_h': 'منذ {n} س',
  'ago_d': 'منذ {n} ي',
  'load_restored': 'تمت استعادة {n} سكروبل',
  'load_ready': 'جاهز للاستيراد',
  'load_connecting': 'جارٍ الاتصال بـ Last.fm…',
  'load_done': 'اكتمل الاستيراد',
  'txt_sec': 'النص',
  'txt_size': 'حجم النص',
  'txt_font': 'الخط',
  'txt_font_def': 'الافتراضي (أندرويد)',
  'font_import': 'استيراد خط',
  'font_import_s': 'ملف ‏.ttf أو ‏.otf (بحد أقصى 3 ميغابايت)',
  'font_remove': 'إزالة الخط المستورد',
  'font_bad': 'لا يمكن استخدام هذا الخط: الملف غير صالح أو يتجاوز 3 ميغابايت',
  'qs_l8_t': 'الخط',
  'art_popular': 'الأشهر',
  'art_recent': 'الأحدث',
  'bio_src_wiki': 'المصدر: ويكيبيديا',
  'bio_src_wiki_orig': 'النص الأصلي · ويكيبيديا',
  'dash_motion_t': 'غلاف متحرك في لوحة التحكم',
  'dash_motion_s': 'يشغّل فيديو المقطع الحالي على بطاقة التشغيل وفي الترويسة. يتطلب أغلفة الفيديو.',
  'onb_cov_t': 'الأغلفة والصور والرسوم المتحركة',
  'onb_cov_s': 'اختر شكل الصور وطريقة عرض الأغلفة ونمط الرسوم المتحركة.',
  'onb_sync_t': 'المزامنة والبطارية',
  'onb_sync_s': 'أبقِ إحصاءاتك محدّثة دون استهلاك الكثير من بطارية هاتفك.',
  'onb_autosync_t': 'المزامنة التلقائية',
  'onb_autosync_s': 'يتحقق التطبيق بانتظام في الخلفية مما إذا كانت لديك مرات استماع جديدة.',
  'onb_freq': 'وتيرة التحقق',
  'onb_every_h': 'كل {h} ساعة',
  'onb_every_1h': 'كل ساعة',
  'load_backup_note': 'تم العثور على نسخة احتياطية: سيتم فحص السكروبلات الأحدث فقط.',
  'dash_nowplay': 'قيد التشغيل',
  'dash_stats': 'الإحصاءات',
  'dash_recent': 'التشغيل الأخير',
  'dash_discover': 'اكتشف',
  'dash_friends': 'الأصدقاء',
  'dash_chart': 'مخطط لوحة المعلومات',
  'dash_calendar': 'التقويم',
  'dash_monthly': 'شهري',
  'cache_video_t': 'الأغلفة المتحركة في الذاكرة',
  'cache_video_s': 'ذاكرة الفيديو المستخدمة: {mem} · {players} مشغّل نشط · {links} رابط في الذاكرة',
  'cache_video_short': 'أغلفة متحركة',
  'cache_video_cleared': 'تم تحرير فيديوهات الأغلفة المتحركة من الذاكرة',
  'cache_memory_section': 'الذاكرة',
  'cache_storage_section': 'التخزين',
  'lvl': 'المستوى {n}',
  'lvl_history': 'سجل المستويات',
  'set_mblur_t': "ضبابية الحركة",
  'menu_copied': "تم النسخ",
  'menu_select': "تحديد",
  'sel_count': "تم تحديد {n}",
  'sel_remove': "إزالة من المفضلة",
  'sel_cancel': "إلغاء",
  'menu_add_folder': "إضافة إلى مجلد",
  'menu_copy_title': "نسخ العنوان",
  'menu_copy_both': "نسخ الفنان – العنوان",
  'set_mblur_s': "ضبابية ناعمة أثناء انتقالات الصفحات وظهور العناصر",
  'ui_widget_bg': "خلفية الودجت",
  'ui_widget_bg_d': "الملصق يستخدم أشكال السمة؛ الموحّد أسود أو أبيض حسب الفاتح/الداكن؛ بلا خلفية شفافة",
  'ui_widget_bg_poster': "ملصق",
  'ui_widget_bg_plain': "موحّد",
  'ui_widget_bg_none': "بلا",
  'about_insp_podium': "إلهام: ضبابية ناعمة في انتقالات الدخول / الخروج",
  'about_insp_metrolist': "إلهام: انزلاق + تلاشٍ بين التبويبات (Material 3)",
  'about_insp_m3skill': "إرشادات الحركة: المنحنيات، النوابض، المحور المشترك",
  'ui_beta': "تجريبي",
  'ui_nothing_red_sub': "أحمر #FF2020",
  'ui_nothing_yellow_sub': "+ أصفر #FFC700",
  'set_living_t': 'أغلفة حية',
  'set_living_s': 'تتحرك الصور بسلاسة مع تأثير خفيف من التكبير والعمق.',
  'set_motion_t': 'أغلفة فيديو',
  'set_motion_s': 'يشغّل الغلاف المتحرك بالفيديو عندما يكون متوفرًا للأغنية.',
  'set_achv_t': 'الإنجازات والمستويات',
  'set_achv_s': 'تابع أهدافك وشاراتك ومستوى حسابك.',
  'cache_img_limit_t': 'حد ذاكرة الصور المؤقتة',
  'cache_img_limit_s': 'الأغلفة وصور الفنانين والصور الرمزية. تُحذف الأقدم أولاً.',
  'cache_vid_limit_t': 'حد ذاكرة الفيديو المؤقتة',
  'cache_vid_limit_s': 'أغلفة متحركة محفوظة على الجهاز لتشغيلها دون اتصال (Android).',
  'cache_video_off': 'متوقف',
  'cache_vid_disk_t': 'الأغلفة المتحركة المحفوظة على الجهاز',
  'cache_vid_disk_s': '{size} · أغلفة متحركة محفوظة',
  'ap_harmony_title': 'نمط الألوان',
  'ap_harmony_mono': 'أحادي اللون',
  'ap_harmony_mono_sub': 'درجة لونية واحدة بشدّات مختلفة. تبقى الأسطح المحايدة بسيطة',
  'ap_harmony_tinted': 'مُلوَّن',
  'ap_harmony_tinted_sub': 'درجة لونية واحدة، وحتى الألوان المحايدة (الخلفيات والحدود والنصوص) تأخذ لمسة خفيفة. لا رمادي محايد',
  'ap_harmony_classic': 'كلاسيكي',
  'ap_harmony_classic_sub': 'Material You القياسي مع عدة درجات متكاملة',
  'ap_harmony_vivid': 'زاهٍ',
  'ap_harmony_vivid_sub': 'درجة لونية واحدة، أكثر تشبّعاً وكثافة',
  'ap_harmony_soft': 'هادئ',
  'ap_harmony_soft_sub': 'درجة لونية واحدة، أكثر خفوتاً وأقرب إلى الرمادي',
  'gr_night1': 'ما زلت مستيقظاً يا {name}؟',
  'gr_night2': 'ليلة مع الموسيقى يا {name}',
  'gr_night3': 'الليالي أجمل مع الموسيقى يا {name}',
  'gr_morning1': 'صباح الخير يا {name}',
  'gr_morning2': 'صباح النشاط يا {name}',
  'gr_morning3': 'بداية يوم رائعة يا {name}',
  'gr_afternoon1': 'مساء الخير يا {name}',
  'gr_afternoon2': 'سعيد برؤيتك مجدداً يا {name}',
  'gr_afternoon3': 'لقد عدت يا {name}',
  'gr_evening1': 'مساء الخير يا {name}',
  'gr_evening2': 'أمسية سعيدة يا {name}',
  'gr_evening3': 'لقد عدت يا {name}',
  'gr_weekend1': 'عطلة أسبوع سعيدة يا {name}',
  'gr_weekend2': 'استمتع بعطلة الأسبوع يا {name}',
  'gr_playing1': 'في قلب الاستماع يا {name}',
  'gr_playing2': 'اختيار رائع يا {name}',
  'gr_playing3': 'الصوت رائع يا {name}',
  'gr_heavy1': 'ما زلت عاشقاً للموسيقى يا {name}',
  'gr_heavy2': 'السكروبلات لا تتوقف يا {name}',
  'gr_birthday1': 'عيد سنوي سعيد لحسابك يا {name}!',
  'gr_birthday2': 'مرّ {years} سنة معاً يا {name}!',
  'gr_catchup1': '{friend} يقترب منك يا {name}!',
  'gr_catchup2': 'انتبه، {friend} خلفك مباشرة يا {name}',
  'gr_christmas1': 'عيد ميلاد مجيد يا {name}!',
  'gr_christmas2': 'أعياد سعيدة يا {name}',
  'gr_newyear1': 'سنة جديدة سعيدة يا {name}!',
  'gr_newyear2': 'سنة مليئة بالموسيقى يا {name}!',
  'gr_easter1': 'فصح مجيد يا {name}!',
  'gr_easter2': 'فصح سعيد يا {name}',
  'gr_spring1': 'حلّ الربيع يا {name}',
  'gr_spring2': 'قائمة تشغيل ربيعية يا {name}؟',
  'gr_summer1': 'أجواء الصيف يا {name}',
  'gr_summer2': 'استمتع بالشمس يا {name}',
  'gr_autumn1': 'أجواء الخريف يا {name}',
  'gr_autumn2': 'تتساقط الأوراق وتبقى الموسيقى يا {name}',
  'gr_winter1': 'شتاء مع الموسيقى يا {name}',
  'gr_winter2': 'تدفّأ بالموسيقى يا {name}',
  'hdr_pick_t': 'اختر صورة من الجهاز',
  'hdr_pick_s': 'تُحفظ داخل التطبيق وتُستخدم بدل الرابط',
  'hdr_pick_set': 'صورة الجهاز قيد الاستخدام (تحل محل الرابط)',
  'hdr_remove_t': 'إزالة صورة الجهاز',
  'hdr_too_big': 'الصورة كبيرة جداً (الحد الأقصى 4 ميغابايت)',
  'hdr_invalid': 'صورة غير صالحة',
  'cache_confirm_t': 'هل تريد مسح هذه الذاكرة المؤقتة؟',
  'cache_confirm_b': 'سيتم حذف {name}. لا يمكن التراجع عن هذا الإجراء.',
  'cache_api_limit_t': 'حد بيانات API',
  'cache_api_limit_s': 'الحجم الأقصى لبيانات API المخزنة. تُحذف الأقدم أولاً.',
  'key_internal_use': 'استخدام مفتاح التطبيق الداخلي',
  'key_internal_help': 'خيار احتياطي: هذا المفتاح مشترك بين المستخدمين وقد يبلغ حدوده أو يتوقف عن العمل، وقد تتعطل بعض الميزات. فضّل مفتاحك الخاص متى أمكن.',
  'key_internal_active': 'مفتاح التطبيق الداخلي',
  'key_fallback_title': 'المفتاح الداخلي كاحتياطي',
  'key_fallback_sub': 'يُستخدم مفتاحك أولًا. وإذا رفضه Last.fm، يعيد التطبيق المحاولة تلقائيًا بالمفتاح الداخلي.',
  'key_use_own': 'استخدام مفتاح API الخاص بي',
  'key_change_title': 'تغيير مفتاح API',
  'key_change_sub': 'استبدل مفتاحك بمفتاح آخر، أو انتقل إلى المفتاح الداخلي للتطبيق.',
  'key_change_sub_internal': 'أنت تستخدم المفتاح المشترك للتطبيق. أضف مفتاحك الخاص حتى لا تعتمد على حدود المستخدمين الآخرين.',
  'key_change_intro': 'أدخل مفتاح API جديدًا لهذا الحساب، أو ارجع إلى المفتاح الداخلي للتطبيق. لن يتغيّر اسم المستخدم ولا إحصاءاتك.',
  'key_change_intro_internal': 'يستخدم هذا الحساب حاليًا المفتاح الداخلي للتطبيق. الصق مفتاح API الخاص بك من Last.fm في الحقل أدناه لاستبداله. لن يتغيّر اسم المستخدم ولا إحصاءاتك.',
  'key_change_hint': 'يتكوّن مفتاح API من 32 حرفًا. يمكنك إنشاؤه أو العثور عليه في last.fm/api/accounts.',
  'key_change_invalid_len': 'يجب أن يتكوّن مفتاح API من 32 حرفًا بالضبط. تأكد من أنك نسخته كاملًا.',
  'key_change_same': 'هذا الحساب يستخدم هذا المفتاح بالفعل. أدخل مفتاحًا مختلفًا.',
  'key_change_check_failed': 'لم يقبل Last.fm هذا المفتاح. تحقق من صحته ومن اتصالك بالإنترنت ثم حاول مرة أخرى.',
  'key_change_favorites_warn': 'سيتم إلغاء الاتصال بالمفضلة لأنه مرتبط بالمفتاح القديم. يمكنك إعادة ربطه لاحقًا باستخدام مفتاحك السري.',
  'key_change_apply': 'تطبيق',
  'key_change_success': 'تم تحديث مفتاح API.',
  'key_internal_fav_note': 'تحتاج المفضلة إلى مفتاح API الخاص بك والمفتاح السري من Last.fm. أضف مفتاحك أعلاه لتتمكن من تفعيلها.',
  'faq_q15': 'هل يمكنني تغيير مفتاح API بعد تسجيل الدخول؟',
  'faq_a15': 'نعم. انتقل إلى الإعدادات > الحساب ثم اضغط على «تغيير مفتاح API». يمكنك استبدال مفتاحك بمفتاح آخر، أو إضافة مفتاحك الخاص إذا كنت قد اخترت المفتاح الداخلي في البداية. تبقى إحصاءاتك كما هي، ويلزم فقط إعادة إعداد الاتصال بالمفضلة.',
  'nothing_wip_badge': 'قيد التحسين',
  'nothing_wip_msg': 'نمط Nothing OS قيد التحسين حاليًا، لذلك لا يتوفر في الوقت الحالي. قد يتم تفعيله في إصدار قادم.',
  'ui_play_preview': 'تشغيل المعاينة',
  'ntf_test_title': '🔔 إشعار تجريبي',
  'ntf_test_body': 'إشعارات LastStats تعمل!',
  'ui_not_enough_data_yet_sy': 'لا توجد بيانات كافية بعد — زامن سجلك الكامل من الإعدادات.',
  'ui_level': 'المستوى {level}',
  'ui_fetching': 'جارٍ جلب {currentYea}… ({yearIndex}/{totalYears})',
  'ui_which_chart': 'أي رسم بياني؟',
  'ui_which_period': 'أي فترة؟',
  'ui_all_time': 'كل الأوقات',
  'ui_exporting': 'جارٍ التصدير…',
  'ui_chart_not_available_fo': 'هذا الرسم البياني غير متاح للفترة المحددة',
  'ui_could_not_generate_the': 'تعذّر إنشاء الصورة. حاول مرة أخرى.',
  'ui_error': 'حدث خطأ ما',
  'ui_loading_history': 'جارٍ تحميل السجل{yearLabel}… {pct}%',
  'ui_charts_will_be_more_ac': 'ستكون الرسوم أدق بعد اكتمال التحميل.',
  'ui_load_the_full_history_': 'حمّل السجل الكامل للوصول إلى كل السنوات.',
  'ui_load': 'تحميل',
  'ui_based_on_scrobbles_all': 'استنادًا إلى {v_hourlyCou} سجل استماع (كل السنوات)',
  'ui_all_available_years': 'كل السنوات المتاحة',
  'ui_based_on_scrobbles_fro': 'استنادًا إلى {v_hourlyCou} سجل استماع من {v_selectedY}',
  'ui_based_on_recent_scrobb': 'استنادًا إلى آخر {v_hourlyCou} سجل استماع',
  'ui_analysing_your_last_20': 'تحليل آخر ~200 سجل استماع',
  'ui_all_time_loading': 'كل الأوقات (بيانات {v_selectedY} قيد التحميل)',
  'ui_all_time_2': 'كل الأوقات',
  'ui_export_a_chart': 'تصدير رسم بياني',
  'ui_scrobble_progression': 'تطور السجلات',
  'ui_your_musical_genres': 'أنواعك الموسيقية',
  'ui_based_on_your_top_arti': 'استنادًا إلى أفضل فنانيك (كل الأوقات)',
  'ui_listening_habits': 'عادات الاستماع',
  'ui_album_distribution': 'التوزيع حسب الألبوم',
  'ui_listening_calendar': 'تقويم الاستماع',
  'ui_daily_activity_to': 'النشاط اليومي — من {first} إلى {last}',
  'ui_daily_activity_all_yea': 'النشاط اليومي — كل السنوات',
  'ui_daily_activity': 'النشاط اليومي — {v_selectedY}',
  'ui_load_history_to_see': 'حمّل السجل لعرض {v_selectedY}',
  'ui_daily_activity_last_12': 'النشاط اليومي — آخر 12 شهرًا',
  'ui_all_years': 'كل السنوات',
  'ui_listening_streaks': 'سلاسل الاستماع',
  'ui_total': 'المجموع',
  'ui_avg_mo': 'المتوسط/شهر',
  'ui_best_month': 'أفضل شهر',
  'ui_hourly_distribution': 'التوزيع بالساعة',
  'ui_activity_by_day_of_wee': 'النشاط حسب يوم الأسبوع',
  'ui_current_streak': 'السلسلة الحالية',
  'ui_d': 'ي',
  'ui_best_streak': 'أفضل سلسلة',
  'ui_best_streak_started_on': 'بدأت أفضل سلسلة في {bestStart}',
  'ui_no_data_for_this_perio': 'لا توجد بيانات لهذه الفترة',
  'ui_load_history_to_displa': 'حمّل السجل لعرض {what}',
  'ui_less': 'أقل',
  'ui_more': 'أكثر',
  'ui_scan_a_profile': 'مسح ملف شخصي',
  'ui_lvl': 'م. {level}',
  'ui_qr_code': 'رمز QR؟',
  'ui_add_a_qr_code_to_the_s': 'هل تريد إضافة رمز QR إلى الصورة المشاركة ليتمكن من يراها من مسح ملفك الشخصي؟',
  'ui_no_qr': 'بدون QR',
  'ui_to_the_app': 'إلى التطبيق',
  'ui_to_last_fm': 'إلى Last.fm',
  'ui_compare_music_taste': 'مقارنة الأذواق الموسيقية',
  'ui_syncing_full_library': 'جارٍ مزامنة البيانات…',
  'ui_see_more': 'عرض المزيد',
  'ui_no_achievements_unlock': 'لم تفتح أي إنجاز بعد. واصل الاستماع لتحصل على أول إنجاز!',
  'ui_no_animated_cover_for_': 'لا يوجد غلاف متحرك لهذا الألبوم',
  'ui_source': 'المصدر: {source}',
  'ui_view_on_last_fm': 'عرض على Last.fm',
  'ui_original_text_last_fm_': 'النص الأصلي: Last.fm — الترجمة: ترجمة جوجل',
  'ui_source_last_fm': 'المصدر: Last.fm',
  'ui_dark': 'داكن',
  'ui_light': 'فاتح',
  'ui_system': 'النظام',
  'ui_colored_widgets': 'ودجات ملونة',
  'ui_tint_home_screen_widge': 'يلوّن الودجات بلون التمييز',
  'ui_search_settings': 'ابحث عن إعداد…',
  'ui_no_settings_found': 'لا توجد إعدادات تطابق بحثك',
  'ui_all': 'الكل',
  'ui_battery_saver': 'توفير البطارية',
  'ui_save_battery_fewer_eff': 'وفّر البطارية بتأثيرات أقل',
  'ui_musical_soulmates': 'توأم الروح الموسيقي',
  'ui_great_compatibility': 'توافق رائع',
  'ui_some_common_ground': 'بعض القواسم المشتركة',
  'ui_fairly_different_taste': 'أذواق مختلفة إلى حد ما',
  'ui_worlds_apart_musically': 'عالمان موسيقيان متضادان',
  'ui_this_is_your_own_profi': 'هذا ملفك الشخصي!',
  'ui_artists_from_your_hist': '{uniqueArti} فنانًا من سجلك · مكتبة {targetUser} الكاملة',
  'ui_artists_from_your_hist_2': '{uniqueArti} فنانًا من سجلك · أفضل 200 لدى {targetUser}',
  'ui_full_library_api': 'المكتبة الكاملة (API)',
  'ui_top_200_artists_tracks': 'أفضل 200 فنان وأغنية (API)',
  'ui_could_not_work_out_the': 'تعذّر حساب التوافق.',
  'ui_music_compatibility': 'التوافق الموسيقي',
  'ui_analyzing_musical_tast': 'جارٍ تحليل الأذواق الموسيقية…',
  'ui_artist': '{v_totalArti} فنان',
  'ui_track': '{v_totalTrac} أغنية',
  'ui_album': '{v_totalAlbu} ألبوم',
  'ui_shared_tracks': 'أغانٍ مشتركة',
  'ui_shared_artists': 'فنانون مشتركون',
  'ui_no_shared_artists_foun': 'لم يتم العثور على فنانين مشتركين.',
  'ui_shared_albums': 'ألبومات مشتركة',
  'ui_play_count_unavailable': 'عدد مرات التشغيل غير متاح لأحدكما.',
  'ui_you_listen_to_this_x_m': 'تستمع إلى هذا أكثر من {theirUsern} بمقدار {x} مرة.',
  'ui_listens_to_this_x_more': '{theirUsern} يستمع إلى هذا أكثر منك بمقدار {x} مرة.',
  'ui_you_both_listen_to_thi': 'كلاكما يستمع إلى هذا بنفس القدر تقريبًا.',
  'ui_plays': '{plays} تشغيل',
  'ui_compatibility': 'التوافق',
  'ui_you_both_love': 'كلاكما يحب',
  'ui_shared_top_artist': 'الفنان المفضل المشترك',
  'ui_achievements': 'الإنجازات',
  'ui_qr_not_recognized_not_': 'لم يتم التعرف على رمز QR — ليس ملفًا شخصيًا في LastStats/Last.fm',
  'ui_scan_a_profile_s_qr_co': 'امسح رمز QR لملف شخصي',
  'ui_favorites': 'المفضلة',
  'ui_advanced_youtube_music': 'عميل متقدم لتطبيق يوتيوب ميوزك.',
  'ui_syncs_the_glyphs_of_no': 'يزامن مصابيح Glyph في هواتف Nothing مع الموسيقى.',
  'ui_sources': 'المصادر',
  'ui_official_flutter_docs_': 'وثائق Flutter الرسمية.',
  'ui_official_material_3_gu': 'دليل Material 3 الرسمي لتطوير Flutter.',
  'ui_flutter_api_reference_': 'مرجع Flutter API لسمة Material 3.',
  'ui_official_flutter_packa': 'حزمة Flutter الرسمية للتخطيطات المتكيفة.',
  'ui_android_widgets': 'ودجات أندرويد',
  'ui_applies_the_accent_col': 'يطبّق لون التمييز على خلفية أدوات الشاشة الرئيسية. عند الإيقاف: أبيض أو أسود خالص.',
  'ui_turns_off_tilt_paralla': 'يعطّل تأثير المنظور عند إمالة الجهاز، ويحدّ من معدل تحديث الشاشة، ويبطّئ التحديثات في الخلفية — وكل شيء آخر يبقى بجودته الكاملة (الصور والتصدير وبطاقات المشاركة).',
  'ui_always_on': 'مفعّل دائمًا',
  'ui_force_eco_mode_on_rega': 'يفرض تفعيل وضع التوفير بغض النظر عن مستوى البطارية.',
  'ui_auto_activate': 'تفعيل تلقائي',
  'ui_turn_on_below_a_batter': 'تفعيل وضع توفير الطاقة عند انخفاض البطارية',
  'ui_switches_on_by_itself_': 'يعمل وضع توفير الطاقة تلقائيًا عندما ينخفض مستوى البطارية. يمكنك اختيار المستوى بالتحديد لاحقًا من الإعدادات.',
  'ui_threshold': 'الحد',
  'ui_choose_the_tab_display': 'اختر علامة التبويب التي تظهر عند تشغيل التطبيق.',
  'ui_the_selected_tab_will_': 'ستظهر علامة التبويب المحددة عند التشغيل القادم للتطبيق.',
  'ui_friends_sync': 'مزامنة الأصدقاء',
  'ui_sync_frequency': 'وتيرة المزامنة',
  'ui_daily': 'يوميًا',
  'ui_resync_everyone': 'إعادة مزامنة الجميع',
  'ui_version_history': 'سجل الإصدارات',
  'ui_could_not_load_release': 'تعذّر تحميل سجل الإصدارات. تحقّق من اتصالك وحاول مرة أخرى.',
  'ui_installed_dev_build_un': 'المثبّتة: نسخة تطوير (الإصدار غير معروف)',
  'ui_installed': 'المثبّتة: {displayVer}',
  'ui_search_a_version_or_ch': 'ابحث عن إصدار أو سجل تغييرات…',
  'ui_official': 'رسمي',
  'ui_no_release_matches_you': 'لا يوجد إصدار مطابق لبحثك.',
  'ui_latest': 'الأحدث',
  'ui_installed_2': 'مثبّتة',
  'ui_no_description': 'لا يوجد وصف لهذا الإصدار.',
  'ui_download': 'تنزيل',
  'ui_view_release': 'عرض الإصدار',
  'ui_details': 'التفاصيل',
  'ui_all_past_releases_chan': 'جميع الإصدارات السابقة وسجلات التغييرات والتنزيلات',
  'ui_please_fill_both_field': 'املأ الحقلين للمتابعة.',
  'svc_title': 'اختر خدمتك',
  'svc_sub': 'يقرأ LastStats استماعاتك من إحدى هاتين الخدمتين.',
  'svc_lfm_s': 'سجل Last.fm الخاص بك.',
  'svc_lfm_paid': 'مجاني',
  'svc_lb_s': 'مجاني ومفتوح المصدر (MetaBrainz). تسجيل دخول بسيط برمز المستخدم الخاص بك.',
  'svc_free': 'مجاني',
  'svc_back': 'تغيير الخدمة',
  'lb_title': 'تسجيل الدخول إلى ListenBrainz',
  'lb_steps': '1. أنشئ حسابًا مجانيًا في ListenBrainz أو سجّل الدخول. 2. افتح إعدادات ListenBrainz. 3. انسخ رمز المستخدم والصقه هنا.',
  'lb_token': 'رمز المستخدم',
  'lb_create': 'إنشاء حساب ListenBrainz',
  'lb_get_token': 'الحصول على رمزي',
  'lb_docs': 'مساعدة API',
  'lb_connect': 'اتصال',
  'lb_invalid': 'الرمز غير صالح. تحقق منه في إعدادات ListenBrainz.',
  'lb_neterr': 'تعذر الوصول إلى ListenBrainz. يرجى التحقق من اتصالك بالإنترنت.',
  'lb_ok': 'تم الاتصال بـ ListenBrainz ({name}).',
  'lb_empty': 'الصق رمزك للمتابعة.',
  'sw_title': 'تم العثور على بيانات محلية',
  'sw_body': 'يحتوي التطبيق بالفعل على {n} استماعًا محفوظًا محليًا. ماذا نفعل مع الخدمة الجديدة؟',
  'sw_transfer': 'نقل',
  'sw_transfer_s': 'يرسل هذه الاستماعات إلى ListenBrainz ويحتفظ بها في التطبيق.',
  'sw_merge': 'دمج',
  'sw_merge_s': 'يحتفظ بالبيانات القديمة ويضيف بيانات الخدمة الجديدة. عند التعارض تكون الأولوية لـ Last.fm.',
  'sw_fresh': 'البدء من الصفر',
  'sw_fresh_s': 'يحذف البيانات المحلية ويعيد التحميل من الخدمة الجديدة.',
  'sw_ok': 'حسنًا',
  'sw_sending': 'جارٍ إرسال الاستماعات… {done} / {total}',
  'sw_merging': 'جارٍ الدمج… {year}',
  'sw_fail': 'فشل النقل. تم الاحتفاظ ببياناتك المحلية.',
  'lfm_create': 'إنشاء حساب Last.fm',
  'conn_lb_desc': 'تُقرأ استماعاتك من ListenBrainz باستخدام رمز المستخدم. لا تُرسل أي طلبات إلى Last.fm.',
  'acct_lb_token': 'رمز ListenBrainz',
  'acct_lb_info': 'يوجد الرمز في إعدادات ListenBrainz. أبقِه سرًّا: فهو يمنح الوصول إلى حسابك.',
  'acct_lb_profile': 'ملف ListenBrainz',
  'acct_lb_view': 'عرض على ListenBrainz',
  'acct_switch': 'تغيير الخدمة',
  'acct_switch_s': 'التبديل من Last.fm إلى ListenBrainz أو العكس',
  'ui_api_key_must_be_32_cha': 'يجب أن يتكون مفتاح API من 32 حرفًا بالضبط.',
  'ui_profile_not_found': 'لم يتم العثور على الملف الشخصي. تحقّق من اسم المستخدم وحاول مرة أخرى.',
  'ui_chart_monthly': 'أعمدة شهرية',
  'ui_chart_cumul': 'التطور',
  'ui_chart_genres': 'الأنواع الموسيقية',
  'ui_chart_habits': 'عادات الاستماع',
  'ui_chart_artists': 'توزيع الفنانين',
  'ui_chart_albums': 'توزيع الألبومات',
  'ui_chart_calendar': 'تقويم الاستماع',
  'ui_chart_streaks': 'سلاسل الاستماع',
  'ui_band_night': 'ليل',
  'ui_band_morning': 'صباح',
  'ui_band_afternoon': 'ظهر',
  'ui_band_evening': 'مساء',
  'qs_t1_t': 'وضع OLED',
  'qs_t1_s': 'خلفية سوداء نقية توفّر الطاقة على شاشات OLED',
  'qs_t2_t': 'وضع توفير الطاقة',
  'qs_t2_s': 'رسوم متحركة وتحديثات خلفية أقل لتوفير البطارية',
  'qs_t3_t': 'إشعارات الأخبار',
  'qs_t3_s': 'تنبيهات بالميزات الجديدة والإصلاحات والإعلانات',
  'qs_t4_t': 'الاستجابة اللمسية',
  'qs_t4_s': 'اهتزازات قصيرة عند اللمس أو التحديد أو السحب',
  'qs_t5_t': 'الإنجازات',
  'qs_t5_s': 'يعرض الإنجازات المفتوحة ومستواك',
  'qs_l1_t': 'لون التمييز',
  'qs_l2_t': 'المظهر',
  'qs_l3_t': 'اللغة',
  'qs_l4_t': 'منصة الموسيقى',
  'qs_l5_t': 'الحساب',
  'qs_l6_t': 'المزامنة',
  'qs_l7_t': 'الذاكرة المؤقتة',
  'img_src_lastfm': 'المصدر: Last.fm',
  'img_src_ytmusic': 'المصدر: YouTube Music',
  'img_src_itunes': 'المصدر: Apple Music',
  'img_src_deezer': 'المصدر: Deezer',
  'img_src_audiodb': 'المصدر: TheAudioDB',
  'img_src_musicbrainz': 'المصدر: MusicBrainz',
  'img_src_wikipedia': 'المصدر: ويكيبيديا',
  'ds_type_artist': 'فنان',
  'ds_type_album': 'ألبوم',
  'ds_type_track': 'أغنية',
  'pf_1': '👤 ملف المستخدم',
  'pf_2': '🎤 أفضل الفنانين — الكل',
  'pf_3': '💿 أفضل الألبومات — الكل',
  'pf_4': '🎵 أفضل الأغاني — الكل',
  'pf_5': '⏱️ الاستماعات الأخيرة',
  'pf_6': '🗓️ هذا الأسبوع',
  'pf_7': '📅 هذا الشهر',
  'pf_8': '📅 آخر 3 أشهر',
  'pf_9': '📅 آخر 6 أشهر',
  'pf_10': '📅 آخر 12 شهرًا',
  'pf_11': '📊 السجل الشهري',
  'pf_12': '❤️ الأغاني المفضلة',
  'pf_13': '🗓️ أفضل الفنانين — الأسبوع',
  'pf_14': '🗓️ الألبومات والأغاني — الأسبوع',
  'ds_tier_next': '{n} / {next} للمستوى التالي',
  'ds_tier_max': 'تم بلوغ المستوى الأقصى 🎉',
  'ds_tier_first': 'استمع إلى هذه الأغنية لفتح أول مستوى (من {n} استماعات).',
  'sl_import': 'جارٍ استيراد بياناتك',
  'sl_done': 'تم الاستيراد!',
  'sl_connect': 'جارٍ الاتصال بـ Last.fm…',
  'sec_chart': 'الرسم البياني / التقويم',
  'stat_avg_day': 'المتوسط / يوم',
  'stat_avg_week': 'المتوسط / أسبوع',
  'stat_days_active': 'الأيام النشطة',
  'stat_scrobbles_week': 'التشغيلات (أسبوع)',
  'accent_purple': 'بنفسجي',
  'accent_blue': 'أزرق',
  'accent_green': 'أخضر',
  'accent_red': 'أحمر',
  'accent_orange': 'برتقالي',
  'accent_pink': 'وردي',
  'accent_teal': 'تركوازي',
  'accent_neutral': 'محايد',
  'shape_title': 'أشكال الصور',
  'shape_covers': 'الأغلفة والفنانون والألبومات',
  'shape_mix': 'مزيج',
  'shape_square': 'مربع',
  'shape_circle': 'دائرة',
  'shape_pick_one': 'أو اختر شكلًا واحدًا',
  'friend_listening': 'يستمع الآن',
  'friend_offline': 'غير متصل',
  'tier_none': 'لا يوجد مستوى',
  'src_title': 'المصادر',
  'src_scrobbles_meta': 'التشغيلات والبيانات الوصفية',
  'src_artwork': 'الغلاف',
  'src_audio_preview': 'معاينة صوتية',
  'src_video_artwork': 'غلاف فيديو',
  'tip_love': 'إضافة إلى المفضلة',
  'rail_expand': 'توسيع الشريط الجانبي',
  'rail_collapse': 'طي الشريط الجانبي',
  'a11y_loading': 'جارٍ التحميل',
  'bk_pick_folder': 'اختر مجلد النسخ الاحتياطي التلقائي',
  'bk_save_title': 'حفظ نسخة LastStats الاحتياطية',
  'bk_pick_file': 'اختر ملف نسخة LastStats الاحتياطية',
  'nch_milestone_d': 'ينبهك عند بلوغ إنجاز في عدد التشغيلات',
  'nch_grand_d': 'تنبيهات خاصة للإنجازات الكبيرة (1K، 10K، 100K، 1M…)',
  'nch_recap_d': 'ملخصات الاستماع اليومية والأسبوعية',
  'nch_update_d': 'ينبهك عند توفر إصدار جديد من LastStats',
  'nch_news_d': 'الميزات الجديدة والإصلاحات والإعلانات حول LastStats',
  'nch_sync_d': 'تقدم مزامنة سجل التشغيلات الكامل',
  'ntf_grand_1000000': 'مليون تشغيل. إنجاز أسطوري. 🎸',
  'ntf_grand_500000': 'نصف مليون تشغيل. أنت لا تتوقف أبدًا. 🎧',
  'ntf_grand_250000': '{n} تشغيل — الموسيقى لا تنتهي. 🎶',
  'ntf_grand_100000': '{n} تشغيل! أنت عاشق حقيقي للموسيقى. 🔥',
  'ntf_grand_50000': '{n} تشغيل. إنجاز مذهل حقًا. 🎵',
  'ntf_grand_25000': '{n} تشغيل وما زلت في أوج حماسك!',
  'ntf_grand_10000': '{n} تشغيل — وصلت إلى خمس خانات! 🎉',
  'ntf_grand_5000': '{n} تشغيل والعدّ مستمر!',
  'ntf_grand_1000': 'أول {n} تشغيل لك. تبدأ الرحلة. 🎵',
  'ntf_update_title': 'LastStats {v} متاح',
  'ntf_update_body': 'إصدار جديد جاهز للتنزيل.',
  'ntf_milestone_title': '🎵 إنجاز: {n} تشغيل',
  'ntf_milestone_body': 'لقد بلغت للتو {n} تشغيل على Last.fm 🎶',
  'ntf_daily_title': '📊 ملخص اليوم · {d}',
  'ntf_weekly_title': '📅 ملخص الأسبوع · {w}',
  'ntf_year_title': '👀 ملخصك لعام {y} جاهز',
  'ntf_year_body': 'اكتشف عامك {y} في الموسيقى: الفنانون والأغاني والألبومات والمزيد.',
  'ntf_recap_body': '{n} تشغيل · الأعلى: {a}',
  'ntf_n_today': '{n} تشغيل اليوم',
  'ntf_n_week': '{n} تشغيل هذا الأسبوع',
  'ntf_top_artist': 'أكثر فنان: {a}',
  'ntf_update_avail': '🆕 تحديث متاح',
  'ntf_update_ready': 'LastStats {v} جاهز — اضغط للعرض.',
  'ntf_sync_title': '🔄 جارٍ مزامنة التشغيلات…',
  'ntf_sync_done': '✅ تمت مزامنة التشغيلات',
  'ntf_sync_new': 'تمت إضافة {n} تشغيل جديد.',
  'ntf_grand_t': '{v} تشغيل!',
  'ntf_year': 'سنة {y}',
  'ntf_week': 'الأسبوع {w}',
  'reorder': 'إعادة الترتيب',
  'sp_login_t': 'تسجيل الدخول إلى Spotify',
  'sp_login_hint': 'سجّلوا الدخول باستخدام بريدكم الإلكتروني وكلمة مرور Spotify. تُغلق النافذة تلقائيًا عند اكتمال الدخول.',
  'sp_risk_note': 'تنبيه: تعتمد هذه الميزة على استدعاءات غير رسمية لـ Spotify وليس على واجهة برمجة رسمية. قد تغيّرها Spotify أو تحظرها في أي وقت، وقد تتوقف عن العمل، وقد يخالف استخدامها شروط استخدام Spotify، مما قد يؤدي إلى فرض قيود على حسابك في Spotify. استخدمها على مسؤوليتك الخاصة.',
  'sp_perf_note': 'الأداء: يشغّل البحث عن Canvas مشغّل ويب مخفيًا في الخلفية ويجري طلبات شبكة إضافية. قد يستهلك ذلك مزيدًا من البطارية والبيانات والذاكرة ويبطّئ التطبيق قليلًا. أزل Spotify من هذه القائمة إذا لاحظت ذلك.',
  'sp_t': 'Spotify (Canvas)',
  'sp_on': 'متصل',
  'sp_off': 'غير متصل',
  'sp_off_s': 'لقد سجّلت الخروج من Spotify. سجّل الدخول مجددًا للحصول على أغلفة Canvas المتحركة.',
  'mv_ytdash_t': 'في لوحة التحكم أيضًا',
  'mv_ytdash_s': 'استخدام YouTube للغلاف المتحرك خلف ملفك الشخصي في لوحة التحكم (معطّل افتراضيًا)',
  'yr_title': 'ملخص العام',
  'yr_loading': 'ملخصك في الطريق، لا تذهب بعيدًا…',
  'yr_error': 'عذرًا، تعذّر تحميل السكروبلات. تحقق من الاتصال.',
  'yr_retry': 'إعادة المحاولة',
  'yr_empty': 'لا توجد سكروبلات في {year}… سنة راحة؟',
  'yr_intro_h': 'عامك {year} في الموسيقى',
  'yr_scrobbles': 'سكروبل',
  'yr_total_intro': 'هذا العام استمعت إلى ما لا يقل عن:',
  'yr_hours': 'أي ما يقارب {h} ساعة من الموسيقى. أذناك تستحقان ميدالية! (تقدير)',
  'yr_top_artist': 'فنانك المفضل',
  'yr_top_artists': 'أفضل الفنانين',
  'yr_top_tracks': 'أفضل الأغاني',
  'yr_top_albums': 'أفضل الألبومات',
  'yr_plays': '{n} مرة تشغيل',
  'yr_months_h': 'عامك شهرًا بشهر',
  'yr_months': 'يناير,فبراير,مارس,أبريل,مايو,يونيو,يوليو,أغسطس,سبتمبر,أكتوبر,نوفمبر,ديسمبر',
  'yr_best_month': 'كان أنشط أشهرك {m} بعدد {n} سكروبل. سخن الجو!',
  'yr_best_day': 'أكثر أيامك نشاطًا {d} بعدد {n} سكروبل. السماعات كادت تشتعل!',
  'yr_when_h': 'متى تستمع',
  'yr_p_night': 'تستمع غالبًا في الليل: بومة ليل بامتياز',
  'yr_p_morning': 'تستمع غالبًا في الصباح: قهوة وقائمة تشغيل، ثنائي لا يُهزم',
  'yr_p_day': 'تستمع غالبًا خلال النهار: موسيقى تصويرية لأيامك',
  'yr_p_evening': 'تستمع غالبًا في المساء: الأجواء هي أسلوبك',
  'yr_peak': 'ذروة استماعك عند الساعة {h}:00 تقريبًا، ويومك المفضل هو {d}.',
  'yr_streak_h': 'انتظامك كأنك مترونوم',
  'yr_streak': 'أيام',
  'yr_style': 'تخصيص',
  'yr_flame_h': 'أغنية سلسلتك',
  'yr_flame_s': 'مرات التشغيل خلال سلسلتك لمدة {n} يومًا',
  'yr_day_h': 'رقمك القياسي مع أغنية واحدة',
  'yr_day_s': 'في يوم واحد، بتاريخ {d}. يا له من شغف!',
  'yr_active': 'استمعت إلى الموسيقى في {n} يومًا من أصل {t}. وبقية الأيام؟ صمت مريب…',
  'yr_disc_h': 'اكتشافات',
  'yr_new': 'فنانًا اكتشفتهم هذا العام. فضولي!',
  'yr_unique': 'استمعت في المجموع إلى {a} فنانًا و{t} أغنية مختلفة. يا له من تنوّع!',
  'yr_card_hours': 'ساعات (تقدير)',
  'yr_card_streak': 'أيام متتالية',
  'yr_friends_h': 'أنت مقابل أصدقائك',
  'yr_rank': 'ترتيبك {r} من {n}',
  'yr_you': 'أنت',
  'yr_twin_h': 'توأمك الموسيقي',
  'yr_twin_s': 'بينكما {n} من الفنانين المفضلين المشتركين. العقول الكبيرة تتفق!',
  'yr_top_track': 'أغنيتك الأولى',
  'yr_top_album': 'ألبومك المفضل',
  'yr_line_h': 'عامك بالتراكم',
  'yr_cal_h': 'عامك في تقويم',
  'yr_share_h': 'أين تذهب مرات تشغيلك',
  'yr_share_err': 'عذرًا، تعذّر إنشاء الصورة. حاول مجددًا.',
  'yr_share_profile': 'استخدام صورة ملفي الشخصي كخلفية',
  'yr_months_full': 'يناير,فبراير,مارس,أبريل,مايو,يونيو,يوليو,أغسطس,سبتمبر,أكتوبر,نوفمبر,ديسمبر',
  'yr_months_gen': 'يناير,فبراير,مارس,أبريل,مايو,يونيو,يوليو,أغسطس,سبتمبر,أكتوبر,نوفمبر,ديسمبر',
  'yr_day_fmt': '{d} {m}',
  'yr_weekdays_full': 'الاثنين,الثلاثاء,الأربعاء,الخميس,الجمعة,السبت,الأحد',
  'sp_need': 'يحتاج Spotify إلى تسجيل الدخول: الملف الشخصي > صفحة الاتصال.',
  'conn_title': 'الاتصالات',
  'conn_btn_t': 'صفحة الاتصال',
  'conn_btn_s': 'Last.fm وSpotify ومفاتيح API',
  'conn_sp_desc': 'يُستخدم لأغلفة الفيديو (Canvas). يلزم حساب Spotify.',
  'conn_connect': 'اتصال',
  'conn_disconnect': 'قطع الاتصال',
  'conn_keys': 'مفاتيح API',
  'conn_manage': 'إدارة الحساب',
  'conn_test': 'اختبار Spotify',
  'conn_testing': 'جارٍ الاختبار…',
  'conn_q_note': 'لـ Spotify Canvas جودة واحدة. إعدادات الجودة تخص Apple Music وYouTube فقط.',
  'conn_lfm_desc': 'يُقرأ سجلّ Last.fm الخاص بكم بمفتاح API الخاص بكم.',
  'conn_lfm_web': 'تسجيل الدخول عبر Last.fm',
  'lfm_login_t': 'تسجيل الدخول إلى Last.fm',
  'lfm_login_hint': 'سجّلوا الدخول في موقع Last.fm. سيتعرّف التطبيق على اسم المستخدم ثم تُغلق النافذة.',
  'lfm_web_sub': 'لا حاجة إلى مفتاح API: يستخدم التطبيق مفتاحه المدمج.',
  'lfm_manual_hint': 'تعذّر العثور على اسم المستخدم تلقائيًا. أدخلوه أدناه بعد تسجيل الدخول.',
  'lfm_manual_label': 'اسم المستخدم',
  'rec': 'موصى به',
  'not_rec': 'غير موصى به',
  'sm_title': 'طريقة الاتصال',
  'sm_key_t': 'مفتاح API الخاص بي',
  'sm_key_s': 'لديك حد استخدام خاص بك، وتتوفر المفضلة.',
  'sm_builtin_t': 'المفتاح المدمج',
  'sm_builtin_s': 'يلزم اسم المستخدم فقط. حد الاستخدام مشترك مع المستخدمين الآخرين.',
  'wl_title': 'مرحبًا',
  'wl_sub': 'أدخلوا اسم مستخدم Last.fm ومفتاح API الخاص بكم.',
  'sr_from_recent': 'من عمليات بحثك الأخيرة',
  'sr_recent': 'عمليات البحث الأخيرة',
  'sr_suggestions': 'اقتراحات',
  'sr_recommended': 'موصى به',
  'sr_best': 'أفضل النتائج',
  'cx_best_month': 'أفضل شهر',
  'cx_active_days': 'الأيام النشطة',
  'cx_peak_hour': 'ساعة الذروة',
  'cx_top_artist': 'الفنان الأول',
  'cx_top_artists': 'أفضل الفنانين',
  'cx_by_month': 'شهريًا',
  'cx_cumulative': 'تراكمي',
  'cx_clock': 'ساعة الاستماع',
  'cx_others': 'أخرى',
  'cx_artist_distribution': 'التوزيع حسب الفنان',
  'cx_daypart': 'أوقات اليوم',
  'cx_night': 'ليل',
  'cx_morning': 'صباحًا',
  'cx_afternoon': 'بعد الظهر',
  'cx_evening': 'مساءً',
  'cx_intensity': 'شدة الأيام',
  'cx_days': 'أيام',
  'cx_busiest': 'أكثر الأيام نشاطًا',
  'cx_weekend': 'أيام الأسبوع والعطلة',
  'up_title': 'تحديث',
  'up_downloading': 'جارٍ التنزيل…',
  'up_perm_title': 'الإذن مطلوب',
  'up_perm_body': 'اسمح بالتثبيت من LastStats في إعدادات أندرويد، ثم عد إلى هنا واضغط إعادة المحاولة.',
  'up_installing': 'جارٍ فتح التثبيت…',
  'up_restart': 'سيُغلق LastStats ثم يُعاد تشغيله.',
  'up_failed': 'فشل التنزيل',
  'up_failed_body': 'افتح الرابط في المتصفح لتثبيت التحديث.',
  'up_retry': 'إعادة المحاولة',
  'up_browser': 'فتح في المتصفح',
  'up_close': 'إغلاق',
  'up_saved': 'تم الحفظ في التنزيلات',
  'up_background': 'المتابعة في الخلفية',
  'ntf_dl_section': 'التنزيلات',
  'ntf_dl_title': 'إشعارات التنزيل',
  'ntf_dl_sub': 'شريط تقدم أثناء التنزيل حتى في الخلفية',
  'ntf_dl_ready': 'اكتمل التنزيل',
  'ntf_dl_failed': 'فشل التنزيل',
  'ntf_act_read': 'وضع علامة مقروء',
  'ntf_act_read_all': 'وضع علامة مقروء على الكل',
  'ntf_act_install': 'تثبيت',
  'ntf_dl_install_hint': 'اضغط لتثبيت التحديث',
  'up_open_downloads': 'فتح التنزيلات',
  'ic_title': 'أيقونة التطبيق',
  'ic_note': 'تتغير الأيقونة عند مغادرة التطبيق في قائمة التطبيقات. على الشاشة الرئيسية أعد وضع التطبيق أو أضف اختصارًا بالزر أدناه.',
  'ic_default': 'كلاسيكي',
  'ic_white': 'فاتح',
  'ic_nothing_black': 'Nothing داكن',
  'ic_nothing_white': 'Nothing فاتح',
  'ic_blue': 'أزرق',
  'ic_red': 'أحمر',
  'ic_pin': 'إضافة إلى الشاشة الرئيسية',
  'lbl_step1_t': 'افتح صفحة الرمز',
  'lbl_step1_s': 'سجّل الدخول إلى ListenBrainz ثم انسخ «رمز المستخدم».',
  'lbl_open': 'فتح ListenBrainz',
  'lbl_step2_t': 'الصق الرمز',
  'lbl_paste': 'لصق',
  'lbl_detected': 'تم العثور على رمز في الحافظة',
  'lbl_use': 'استخدام',
  'lbl_format_ok': 'صيغة الرمز صحيحة',
  'lbl_format_bad': 'يبدو الرمز هكذا: xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx',
  'lbl_err_format': 'هذا ليس رمزًا. لا تكتب اسم المستخدم: انسخ «رمز المستخدم» من إعدادات ListenBrainz.',
  'lbl_err_invalid': 'رفض ListenBrainz هذا الرمز. تأكد أنه كامل أو انسخ رمزًا جديدًا.',
  'lbl_err_rate': 'يطلب ListenBrainz الانتظار قليلًا. حاول مجددًا بعد ثوانٍ.',
  'lbl_err_server': 'خادم ListenBrainz لا يستجيب بشكل صحيح. حاول مجددًا بعد قليل.',
  'lbl_err_net': 'تعذّر الاتصال بـ ListenBrainz. تحقق من اتصالك.',
  'lbl_err_after': 'تم قبول الدخول لكن فتح التطبيق فشل: {e}',
  'lbl_options': 'خيارات',
  'lbl_why': 'يسرّع الرمز قراءة سجلك ويتيح إضافة المقاطع إلى المفضلة.',
  'lbl_connected': 'تم تسجيل الدخول باسم {u}',
  'svc_recommended': 'موصى به',
  'lfm_seg_key': 'مفتاحي',
  'lfm_seg_builtin': 'المفتاح المدمج',
  'lfm_seg_web': 'الموقع',
  'acct_lb_change': 'تغيير الرمز',
  'acct_lb_change_s': 'الصق رمز ListenBrainz جديدًا',
  'acct_lb_changed': 'تم تحديث الرمز',
  'bk_keys_desc_lb': 'اختر بيانات دخول ListenBrainz التي تريد استعادتها من هذه النسخة.',
  'lbl_restore_bad': 'لا تحتوي هذه النسخة على بيانات دخول صالحة.',
  'lbl_restored': 'تمت استعادة النسخة',
  'lbl_step3_t': 'تسجيل الدخول',
  'lbl_api_lb': 'يستخدم رمز ListenBrainz الخاص بك. الحد: طلب واحد في الثانية، يُدار تلقائيًا.',
  'lbl_key_needed': 'المفاتيح العامة معطّلة: أضف مفتاح Last.fm API الخاص بك من الإعدادات › الاتصالات.',
  'lfm_lb_sec': 'Last.fm كاحتياطي (وضع ListenBrainz)',
  'lfm_lb_img': 'صور Last.fm',
  'lfm_lb_img_s': 'إذا لم يكن لدى أي مصدر آخر صورة، يتم السؤال عن Last.fm.',
  'lfm_lb_meta': 'تفاصيل Last.fm',
  'lfm_lb_meta_s': 'تكمل المعلومات الناقصة: المستمعون، عدد التشغيلات، الوسوم، النبذة، الفنانون المشابهون.',
  'lfm_lb_charts': 'قوائم Last.fm والبحث',
  'lfm_lb_charts_s': 'تُستخدم فقط عندما لا يُرجع ListenBrainz شيئًا.',
  'lfm_lb_note': 'بيانات ListenBrainz لها الأولوية دائمًا. يكمل Last.fm ما ينقص فقط باستخدام المفتاح المدمج. لا يتم أبدًا قراءة سجل استماعك من Last.fm.',
  'lfm_lb_nokey': 'لا يحتوي هذا الإصدار على مفتاح Last.fm مدمج، لذا لا يمكن استخدام Last.fm هنا.',
  'lfm_lb_card': 'يُستخدم فقط كاحتياطي للصور والتفاصيل والقوائم (انظر المفاتيح أعلاه).',
  'lfm_key_missing_build': 'لا يحتوي هذا الإصدار على مفتاح Last.fm مدمج (كان السر LS_KEYS مفقودًا أثناء البناء). يرجى التحديث إلى إصدار أحدث.',
  'api_img_sec': 'مصادر الصور',
  'api_img_sub': 'اسحب للترتيب. يُستخدم أول مصدر مفعّل يجد صورة.',
  'api_vid_sec': 'مصادر الفيديو',
  'api_img_clear': 'مسح ذاكرة الصور المؤقتة (لتطبيق الترتيب الجديد)',
  'api_img_cleared': 'تم مسح ذاكرة الصور المؤقتة',
  'api_help': '«طلبات اليوم»: عدد الاستدعاءات المرسلة إلى الخدمات منذ منتصف الليل. «الأخطاء»: استدعاءات فاشلة (الخدمة متوقفة أو الوصول مرفوض أو لا توجد شبكة). «المحدودة»: ردود «طلبات كثيرة جدًا» من خدمة ما، فتُوقَف مؤقتًا لفترة قصيرة.',
  'err_bad_response': 'أعاد الخادم ردًا غير صالح. قد تكون الخدمة غير متاحة أو قيد الصيانة. يرجى المحاولة مرة أخرى بعد قليل.',
  'dash_offline_cache': 'تعذر الاتصال بالخادم. يتم عرض البيانات المحفوظة على هذا الجهاز.',
  'news_btn': 'الأخبار',
  'news_btn_sub': 'الأعطال وأعمال الصيانة والإعلانات',
  'news_load_failed': 'تعذر تحميل الأخبار. يرجى التحقق من اتصالك بالإنترنت ثم المحاولة مرة أخرى.',
  'news_retry': 'إعادة المحاولة',
  'faq_lfm_h': 'الأسئلة الشائعة حول Last.fm',
  'faq_lb_h': 'الأسئلة الشائعة حول ListenBrainz',
  'ap_cov_section': 'الأغلفة والإنجازات',
  'faq_lfm_q1': 'كيف أحصل على مفتاح API من Last.fm؟',
  'faq_lfm_a1': 'سجّلوا الدخول إلى Last.fm، وافتحوا last.fm/api/account/create، وأدخلوا اسم التطبيق ووصفًا قصيرًا (يمكن ترك عنوان الاستدعاء فارغًا)، ثم انسخوا «مفتاح API» الظاهر في last.fm/api/accounts. أدخلوه في LastStats مع اسم مستخدم Last.fm الخاص بكم. المفتاح ملك لكم: لا يملك LastStats أي مفتاح مشترك.',
  'faq_lfm_q4': 'كيف تصل مقاطعي المسموعة إلى Last.fm؟',
  'faq_lfm_a4': 'يكتفي LastStats بعرض عمليات الـ scrobble الخاصة بكم ولا يسجّل أيًّا منها. استخدموا تطبيق scrobble أو مشغّلًا يدعم Last.fm (مثل Pano Scrobbler على أندرويد) وسجّلوا الدخول فيه إلى حسابكم على Last.fm.',
  'faq_lfm_q5': 'لماذا لا تظهر آخر عمليات الـ scrobble لدي؟',
  'faq_lfm_a5': 'تحققوا أولًا من أن تطبيق الـ scrobble يعمل: يجب أن يظهر المقطع في ملفكم الشخصي على last.fm. ثم اسحبوا الشاشة للأسفل لتحديث LastStats. تحدّ Last.fm من عدد الطلبات التي يمكن لأي تطبيق إرسالها، لذلك يباعد LastStats بين طلباته: قد يستغرق السجل الكبير جدًا بعض الوقت في أول مزامنة.',
  'faq_lb_q1': 'أين أجد رمز المستخدم الخاص بي في ListenBrainz؟',
  'faq_lb_a1': 'سجّلوا الدخول إلى listenbrainz.org وافتحوا listenbrainz.org/settings/ وانسخوا «User token». احتفظوا به سرًّا: فهو يعرّف بكم. في LastStats أدخلوا اسم مستخدم ListenBrainz (وهو اسم مستخدم MusicBrainz) والرمز. يبقى الرمز على جهازكم فقط.',
  'faq_lb_q2': 'هل ListenBrainz مجاني؟',
  'faq_lb_a2': 'نعم. ListenBrainz مشروع مفتوح المصدر تابع لمؤسسة MetaBrainz غير الربحية، واستخدامه مجاني. يحتاج LastStats إلى رمز المستخدم فقط: لا حاجة إلى إنشاء مفتاح API. مقاطعكم المسموعة بيانات عامة منشورة برخصة CC0.',
  'faq_lb_q3': 'لماذا إحصائياتي فارغة أو غير موجودة؟',
  'faq_lb_a3': 'يحسب ListenBrainz الإحصائيات على خوادمه الخاصة، لذا قد تتأخر في الحساب الجديد أو بعد استيراد كبير أو عند ازدحام الخدمة. في هذه الحالة تردّ الواجهة ببساطة بأن لا شيء جاهز بعد. تظهر مقاطعكم المسموعة أولًا ثم تلحق بها الإحصائيات. يرجى المحاولة مرة أخرى بعد قليل.',
  'faq_lb_q4': 'كيف أنقل سجل Last.fm الخاص بي إلى ListenBrainz؟',
  'faq_lb_a4': 'سجّلوا الدخول إلى listenbrainz.org (يلزم حساب MusicBrainz) وافتحوا listenbrainz.org/import-data/ لاستيراد مقاطعكم المسموعة من Last.fm. عندما يستورد كثيرون في الوقت نفسه قد يستغرق الأمر بعض الوقت. وعند تغيير الخدمة يعرض عليكم LastStats أيضًا نقل عمليات الـ scrobble المحفوظة على جهازكم.',
  'faq_lb_q5': 'كيف أرسل مقاطعي المسموعة إلى ListenBrainz؟',
  'faq_lb_a5': 'يكتفي LastStats بعرض مقاطعكم المسموعة. لتسجيلها، استخدموا مشغّلًا أو تطبيق scrobble متوافقًا مع ListenBrainz وسجّلوا الدخول برمزكم؛ وتجدون قائمة التطبيقات المدعومة على listenbrainz.org. تذكّروا أن مقاطعكم المسموعة عامة.',
  'yr_ctx_month': 'المقطع الأكثر استماعًا ({m})',
  'yr_ctx_peak': 'المقطع الأكثر استماعًا في هذه الساعات',
  'yr_ctx_artist': 'المقطع الأكثر استماعًا لـ {a}',
  'yr_ctx_disc': 'المقطع الأكثر استماعًا ضمن اكتشافاتكم',
  'yr_bg_full': 'صورة بملء الشاشة',
  'yr_bg_band': 'صورة في شريط علوي',
  'yr_bg_none': 'بدون صورة',
  'yr_sum_cover': 'صورة المركز الأول',
  'yr_sum_profile': 'الملف الشخصي',
  'yr_sum_none': 'بدون',
  'yr_open_h': '{year}: بينك وبين الموسيقى تطايرت الشرارات',
  'yr_open_s': 'هل نعيد الشريط؟',
  'yr_guess_tip': 'ضع رهانك',
  'yr_guess_ok': 'إصابة مباشرة! أنت تعرف أذنيك جيدًا.',
  'yr_guess_no': 'ليس تمامًا! إليك الرقم الحقيقي:',
  'yr_pack_title': 'أبرز فنانيك',
  'yr_pack_cards': 'بطاقات للجمع',
  'yr_pack_hint': 'اسحب للأعلى للفتح',
  'yr_pack_sfx': '*شررر*',
  'yr_rar_1': 'أسطورية',
  'yr_rar_2': 'ملحمية',
  'yr_rar_3': 'نادرة',
  'yr_myst_track': 'هل تعرف هذا اللحن؟',
  'yr_myst_album': 'هل تعرف هذا الغلاف؟',
  'yr_myst_btn': 'اكشف',
  'yr_myst_np': 'مقطوعة غامضة…',
  'yr_link_h': 'ما يجمعكما',
  'yr_link_s': 'قاسمكما المشترك: تنتقلان من **{a}** إلى **{b}** بلا أي انتقال. لديكما **{n}** من الفنانين المفضلين المشتركين. مثير للإعجاب.',
  'yr_link_s1': 'قاسمكما المشترك: **{a}**. لديكما **{n}** فنان مفضل مشترك. إنها البداية!',
  'yr_total_t': 'كانت سنة حافلة بالاستماع',
  'yr_total_s': 'لذلك قمنا بالحساب…',
  'yr_total_h': 'استماعك في {year}',
  'yr_tier_1': 'ليس سيئًا',
  'yr_tier_2': 'مثير للإعجاب',
  'yr_tier_3': 'لافت',
  'yr_tier_4': 'أسطوري',
  'yr_first_h': 'أول أغنية لك في {year}',
  'yr_first_s': 'في {d} الساعة {t}',
  'yr_q_artists': 'كم فنانًا مختلفًا استمعت إليه في {year}؟',
  'yr_q_artists_r': 'فنانًا مختلفًا',
  'yr_pack_intro': 'مفضلوك الخمسة مختبئون في الداخل…',
  'yr_q_month': 'ما الشهر الأكثر استماعًا لديك؟',
  'yr_q_month_r': 'شهرك القياسي. هل نلقي نظرة أقرب؟',
  'yr_st_t': 'بينك وبين موسيقاك تطايرت الشرارات',
  'yr_st_s': 'إذن، ما حالتك الموسيقية؟',
  'yr_st_h': 'حالتك الموسيقية',
  'yr_st_tri': 'مثلث حب',
  'yr_st_tri_s': 'محتار بين **{a}** و**{b}**: الفرق **{n}** استماعًا فقط.',
  'yr_st_soul': 'توأم الروح',
  'yr_st_soul_s': '**{a}** وحده يمثل **{p}%** من استماعاتك. الأمر جاد.',
  'yr_st_exp': 'روح مستكشفة',
  'yr_st_exp_s': 'أفضل 10 لديك لا تتجاوز **{p}%** من استماعاتك: أنت تذهب إلى كل مكان.',
  'yr_st_loyal': 'وفيّ لذوقه',
  'yr_st_loyal_s': 'أفضل 5 لديك تمثل **{p}%** من استماعاتك. أنت تعرف ما تحب.',
  'yr_twinq_t': 'هل كنت تعلم أن لديك توأمًا؟',
  'yr_twinq_s': 'موسيقيًا بالطبع.',
  'yr_card_plays': 'الاستماعات',
  'yr_card_share': 'حصة السنة',
  'yr_card_since': 'منذ',
  'yr_card_fav': 'الأغنية المفضلة',
  'yr_card_tap': 'انقر على بطاقة لإبرازها',
  'yr_sound_on': 'تشغيل المؤثرات الصوتية',
  'yr_sound_off': 'إيقاف المؤثرات الصوتية',
};
