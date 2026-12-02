// lib/l10n/strings_ru.dart
// ══════════════════════════════════════════════════════════════════════════
//  Russian
// ══════════════════════════════════════════════════════════════════════════

import '../services/data_source.dart';
import "app_strings.dart";

class AppStringsRu implements AppStrings {
  const AppStringsRu();

  @override String get period7day => 'Неделя';
  @override String get period1month => 'Месяц';
  @override String get period3month => '3 месяца';
  @override String get period6month => '6 месяцев';
  @override String get period12month => 'Год';
  @override String get periodOverall => 'Всё время';
  @override String get navDashboard => 'Обзор';
  @override String get navSearch => 'Поиск';
  @override String get navRankings => 'Рейтинги';
  @override String get navCharts => 'Графики';
  @override String get navHistory => 'История';
  @override String get navSettings => 'Настройки';
  @override String get cacheTitle => 'Хранилище';
  @override String get cacheUsage => 'Использовано';
  @override String get cacheLimit => 'Лимит хранилища';
  @override String get cacheLimitHint => 'По достижении лимита давно не используемые изображения удаляются автоматически.';
  @override String get cacheClearSection => 'Очистить';
  @override String get cacheImages => 'Изображения';
  @override String get cacheImagesSubtitle => 'Обложки исполнителей, альбомов и треков';
  @override String get cacheApiData => 'Данные API';
  @override String get cacheApiDataSubtitle => 'Топ исполнителей, альбомов, недавние треки…';
  @override String get cacheScrobbles => 'История скробблов';
  @override String get cacheScrobblesSubtitle => DataSource.lb ? 'Вся ваша история прослушиваний, загруженная из ListenBrainz' : 'Вся ваша история прослушиваний, загруженная из Last.fm';
  @override String get cacheClearBtn => 'Очистить';
  @override String get cacheConfirmScrobblesTitle => 'Очистить историю скробблов?';
  @override String get cacheConfirmScrobblesBody => 'Вся история будет удалена и загружена заново при следующем запуске.';
  @override String get cacheConfirmAllTitle => 'Очистить весь кэш?';
  @override String get cacheConfirmAllBody => 'Изображения, данные API и история скробблов будут полностью удалены.';
  @override String get cacheDelete => 'Удалить';
  @override String get commonArtists => 'Исполнители';
  @override String get commonAlbums => 'Альбомы';
  @override String get commonTracks => 'Треки';
  @override String get commonNoResults => 'Нет результатов';
  @override String get commonRetry => 'Повторить';
  @override String get commonCancel => 'Отмена';
  @override String get commonApply => 'Применить';
  @override String get commonPlays => 'прослушиваний';
  @override String get commonListeners => 'слушателей';
  @override String get commonNowPlayingBadge => 'СЕЙЧАС';
  @override String get commonNowPlayingLong => 'Сейчас играет';
  @override String get commonRecentTracks => 'Недавние треки';
  @override String get commonNoRecentTracks => 'Нет недавних треков';
  @override String get commonTopArtists => 'Топ исполнителей';
  @override String get rankingsTitle => 'Рейтинги';
  @override String get rankingsPodium => 'Пьедестал';
  @override String get rankingsContinued => 'Остальная часть рейтинга';
  @override String get rankingsAllYears => 'Все годы';
  @override String get chartsTitle => 'Графики';
  @override String get chartsMonthly => 'Скробблы (12 месяцев)';
  @override String get chartsArtistDist => 'Топ исполнителей (распределение)';
  @override String get chartsMainstreamTitle => 'Мейнстрим и скрытые жемчужины';
  @override String get chartsMainstreamSubtitle => 'Мировая популярность ваших любимых исполнителей.';
  @override String get chartsCompute => 'Рассчитать';
  @override String get chartsRecompute => 'Пересчитать';
  @override String get chartsGem => 'Скрытая жемчужина';
  @override String get chartsMainstream => 'Мейнстрим';
  @override String get historyTitle => 'История';
  @override String get historySubtitle => 'Ваши прослушивания день за днём';
  @override String get historyToday => 'Сегодня';
  @override String get historySelectDate => 'Выберите дату';
  @override String get historyChronological => 'Хронологически';
  @override String get historyList => 'Список';
  @override String get historyStats => 'Статистика';
  @override String get historyNoTracks => 'В этот день прослушиваний не было';
  @override String get historyTopArtists => 'Топ исполнителей';
  @override String get historyTopAlbums => 'Топ альбомов';
  @override String get historyTopTracks => 'Топ треков';
  @override String get historyHourTracks => 'трек';
  @override String get searchTitle => 'Поиск';
  @override String get searchProfiles => 'Профили';
  @override String get searchHintBar => 'Исполнитель, альбом, трек или профиль…';
  @override String get searchHintProfiles => DataSource.lb ? 'Найти пользователя ListenBrainz' : 'Найти пользователя Last.fm';
  @override String get searchHintArtists => 'Найти исполнителя';
  @override String get searchHintAlbums => 'Найти альбом';
  @override String get searchHintTracks => 'Найти песню';
  @override String get searchTypePrompt => 'Введите текст в строке поиска выше';
  @override String get searchAll => 'Все';
  @override String get searchFolders => 'Папки';
  @override String get searchFoldersHint => 'Создайте папку, чтобы сохранять треки, альбомы или исполнителей.';
  @override String get perDay => 'в день';
  @override String get activityDays => 'дней активности';
  @override String get dashStats => 'Статистика';
  @override String get dashTopTracks => 'Топ треков';
  @override String get dashFriends => 'Друзья';
  @override String get dashRefresh => 'Обновить';
  @override String get dashRefreshFriends => 'Обновить друзей';
  @override String get dashScrobbles => 'скробблов';
  @override String get dashScrobblesPerDay => 'в день';
  @override String get dashDaysActive => 'дней активности';
  @override String get dashLastTrack => 'Последний трек';
  @override String get dashArtist1 => 'Исполнитель №1';
  @override String get dashAlbum1 => 'Альбом №1';
  @override String get dashTrack1 => 'Трек №1';
  @override String get dashNoFriends => 'Друзья не найдены';
  @override String get dashResetCache => 'Сбросить кэш';
  @override String get dashResetCacheConfirm => DataSource.lb ? 'Все локально сохранённые данные скробблов будут удалены и загружены заново с ListenBrainz.' : 'Все локально сохранённые данные скробблов будут удалены и загружены заново с Last.fm.';
  @override String get dashFriendsActivity => DataSource.lb ? 'Активность ваших друзей на ListenBrainz' : 'Активность ваших друзей на Last.fm';
  @override String get settingsTitle => 'Настройки';
  @override String get settingsAppearance => 'Внешний вид';
  @override String get settingsTheme => 'Тема';
  @override String get settingsThemeAuto => 'Авто';
  @override String get settingsThemeLight => 'Светлая';
  @override String get settingsThemeDark => 'Тёмная';
  @override String get settingsAccentColor => 'Акцентный цвет';
  @override String get settingsAccentAuto => 'Авто';
  @override String get settingsCustomColor => 'Свой цвет';
  @override String get settingsCustomColorEdit => 'Изменить';
  @override String get settingsDynamicColor => 'Динамический цвет';
  @override String get settingsDayNightAccent          => 'Акцент день/ночь';
  @override String get settingsDayNightAccentToggle    => 'Разные цвета днём и ночью';
  @override String get settingsDayNightAccentToggleSub => 'Использует другой акцентный цвет для тёмной темы.';
  @override String get settingsDayNightAccentDark      => 'Цвет (тёмная тема)';
  @override String get settingsDayNightUseHours        => 'Использовать точное время';
  @override String get settingsDayNightUseHoursSub     => 'Меняет цвет по времени суток, а не по активной теме.';
  @override String get settingsDayNightDayStart        => 'День начинается в';
  @override String get settingsDayNightNightStart      => 'Ночь начинается в';
  @override String get settingsMaterialYou => 'Material You';
  @override String get settingsMaterialYouSub => 'Использует цвета обоев Android (Android 12 и новее)';
  @override String get settingsMusicColor => 'Цвет из музыки';
  @override String get settingsMusicColorSub => 'Берёт акцентный цвет с обложки воспроизводимого трека';
  @override String get settingsMusicColorNote => 'Основной цвет текущей обложки альбома заменяет акцентный цвет.';
  @override String get settingsMusicColorLocked => 'Сначала отключите Material You';
  @override String get settingsStartupPage => 'Начальная страница';
  @override String get settingsStartupTab => 'Вкладка при запуске';
  @override String get settingsDashboardSection => 'Обзор';
  @override String get settingsHeaderImage => 'Изображение заголовка';
  @override String get settingsHeaderImageSub => 'Выбранная обложка отображается как фон главного экрана.';
  @override String get settingsHeaderSource => 'Источник';
  @override String get settingsHeaderPeriod => 'Период';
  @override String get settingsHeaderAnimation => 'Переход';
  @override String get settingsHeaderAnimationSub => 'Анимация при смене обложки.';
  @override String get settingsHeaderBlur => 'Размытие';
  @override String get settingsHeaderBlurNone => 'Нет';
  @override String get settingsHeaderCustomUrl => 'URL изображения';
  @override String get settingsHeaderCustomUrlHint => 'https://example.com/image.jpg';
  @override String get settingsHeaderCustomUrlSub => 'Вставьте прямую ссылку на изображение (jpg, png, webp…).';
  @override String get settingsHeaderApply => 'Применить';
  @override String get settingsHeaderFallback => 'Изображение по умолчанию';
  @override String get settingsHeaderFallbackSub => 'Изображение в шапке, когда ничего не воспроизводится.';
  @override String get settingsHeaderFallbackUrlLabel => 'URL изображения по умолчанию';
  @override String get settingsVisibleSections => 'Видимые разделы';
  @override String get settingsNowPlayingSection => 'Сейчас играет';
  @override String get settingsStatsSection => 'Статистика';
  @override String get settingsTopArtistsSection => 'Топ исполнителей';
  @override String get settingsTopTracksSection => 'Топ треков';
  @override String get settingsFriendsSection => 'Друзья';
  @override String get settingsFriendsSectionSub => DataSource.lb ? 'Активность ваших друзей на ListenBrainz' : 'Активность ваших друзей на Last.fm';
  @override String get settingsAccount => 'Аккаунт';
  @override String get settingsConnectedProfile => DataSource.lb ? 'Подключённый профиль ListenBrainz' : 'Подключённый профиль Last.fm';
  @override String get settingsLogout => 'Выйти';
  @override String get settingsLogoutTitle => 'Выйти из аккаунта?';
  @override String get settingsLogoutContent => 'Ваши учётные данные будут удалены.';
  @override String get settingsLogoutConfirm => 'Выйти';
  @override String get settingsBackup => 'Резервное копирование и восстановление';
  @override String get settingsExport => 'Экспорт настроек';
  @override String get settingsExportSub => 'Копирует ваши настройки в формате JSON в буфер обмена, чтобы сохранить или поделиться';
  @override String get settingsImport => 'Восстановить резервную копию';
  @override String get settingsImportSub => 'Восстанавливает настройки из ранее экспортированного JSON';
  @override String get settingsBackupInfo => 'Включает: тему, цвета, ключ API, имя пользователя, заголовок, избранное. Совместимо между версиями.';
  @override String get settingsUpdates => 'Обновления';
  @override String get settingsAutoUpdate => 'Автоматическая проверка';
  @override String get settingsAutoUpdateSub => 'Раз в день проверяет наличие новой версии в фоновом режиме.';
  @override String get settingsCheckNow => 'Проверить сейчас';
  @override String get settingsUpToDate => 'Обновлено';
  @override String get settingsCheckFailed => 'Не удалось проверить обновления. Проверьте подключение к интернету и повторите попытку.';
  @override String get settingsDownload => 'Скачать';
  @override String get settingsViewRelease => 'Просмотреть';
  @override String get settingsAbout => 'О приложении';
  @override String get settingsVersion => 'Версия';
  @override String get settingsWebVersion => 'Веб-версия';
  @override String get settingsWebVersionSub => 'sanobld.github.io/LastStats';
  @override String get settingsSourceCode => 'Исходный код';
  @override String get settingsSourceCodeSub => 'github.com/SanoBld/LastStats-App';
  @override String get settingsLanguage => 'Язык';
  @override String get settingsAboutProjectDesc => 'LastStats, личный проект с открытым исходным кодом. Может содержать ошибки.';
  @override String get settingsAboutSupport => 'Поддержать проект';
  @override String get settingsAboutSupportSub => '⭐ Поставьте звезду на GitHub';
  @override String get settingsFaq => 'Частые вопросы';
  @override String get headerNowPlaying => 'Сейчас играет';
  @override String get headerTopTrack => 'Трек №1';
  @override String get headerTopAlbum => 'Альбом №1';
  @override String get headerTopArtist => 'Исполнитель №1';
  @override String get headerCustomImage => 'Своё изображение';
  @override String get headerThemeColor => 'Цвет темы';
  @override String get headerAnimNone => 'Нет';
  @override String get headerAnimFade => 'Затухание';
  @override String get headerAnimSlide => 'Сдвиг';
  @override String get headerAnimZoom => 'Масштаб';
  @override String get headerPeriodWeek => 'Неделя';
  @override String get headerPeriodMonth => 'Месяц';
  @override String get headerPeriodAllTime => 'Всё время';
  @override String get colorPickerTitle => 'Свой цвет';
  @override String get colorPickerHue => 'Оттенок';
  @override String get colorPickerSaturation => 'Насыщенность';
  @override String get colorPickerBrightness => 'Яркость';
  @override String get colorPickerQuickColors => 'Быстрые цвета';
  @override String get colorPickerInvalid => 'Неверный формат';
  @override String get colorCustomTooltip => 'Свой';
  @override String get exportTitle => 'Экспорт настроек';
  @override String get exportFilename => 'Имя файла';
  @override String get exportJsonContent => 'Содержимое JSON';
  @override String get exportInfo => 'Скопируйте этот JSON, вставьте в текстовый файл и назовите его с расширением .json';
  @override String get exportCopy => 'Копировать JSON';
  @override String get exportCopied => 'Скопировано!';
  @override String get importTitle => 'Восстановить резервную копию';
  @override String get importHintLabel => 'Вставьте сюда резервную копию LastStats.';
  @override String get importEmpty => 'Нечего импортировать: поле пустое. Вставьте JSON, экспортированный из LastStats.';
  @override String get importInvalidJson => 'Неверный JSON.';
  @override String get importUnknownFile => 'Файл не распознан.';
  @override String get importInvalidFormat => 'Неверный формат.';
  @override String get importSuccess => 'Настройки успешно восстановлены ✓';
  @override String get importRestore => 'Восстановить';
  @override String get setupImportJson => 'Импортировать JSON';
  @override String get setupImportHintLabel => 'Вставьте ниже содержимое файла JSON.';
  @override String get setupImportNote => '{ "username": "…", "api_key": "…" }';
  @override String get setupImportFormat => '{ "username": "...", "api_key": "..." }';
  @override String get setupInvalidFields => 'Неверный JSON: отсутствуют поля "username" или "api_key".';
  @override String get detailTracklist => 'Треки';
  @override String get detailAlbumLabel => 'Альбом';
  @override String get detailDuration => 'Длительность';
  @override String get detailTopTracks => 'Популярные треки';
  @override String get detailTopAlbums => 'Популярные альбомы';
  @override String get detailBioReadMore => 'Читать далее';
  @override String get detailBioReadLess => 'Свернуть';
  @override String get detailUserPlays => 'ваши прослушивания';
  @override String get detailGlobalPlays => 'всего прослушиваний';
  @override String get detailUserRank => 'место';
  @override String get detailUserRankNA => 'Н/Д';
  @override String get detailGlobalListeners => 'слушателей';
  @override String get detailPeriod => 'Период';
  @override String get detailBiography => 'Биография';
  @override String get detailGlobalListenersLabel => 'Слушатели';
  @override String get detailTranslate => 'Перевести';
  @override String get detailShowOriginal => 'Показать оригинал';
  @override String get detailLyrics => 'Текст песни';
  @override String get detailLyricsNotFound => 'Текст песни недоступен';
  @override String get detailCopyLyrics => 'Копировать текст';
  @override String get detailLyricsCopied => 'Текст скопирован';

  @override String get detailShoutbox => 'Обсуждение на Last.fm';
  @override String get detailShoutboxReply => 'Ответить';  @override String get dashPerWeek => 'в неделю';
  @override String get onboardSkip => 'Пропустить';
  @override String get onboardNext => 'Далее';
  @override String get onboardFinish => 'Готово';
  @override String get onboardBack => 'Назад';
  @override String get onboardAppearanceTitle => 'Настройте свой стиль';
  @override String get onboardAppearanceSub => 'Выберите светлую или тёмную тему, акцентный цвет и параметры отображения.';
  @override String get onboardNotifTitle => 'Будьте в курсе';
  @override String get onboardNotifSub => 'Выберите, какие уведомления вы хотите получать и должен ли телефон вибрировать.';
  @override String get onboardFavTitle => 'Ваши избранные профили';
  @override String get onboardFavSub => DataSource.lb ? 'Добавьте друзей из ListenBrainz, чтобы быстро открывать их профили в приложении.' : 'Добавьте друзей из Last.fm, чтобы быстро открывать их профили в приложении.';
  @override String get onboardFavHint => DataSource.lb ? 'Имя пользователя ListenBrainz' : 'Имя пользователя Last.fm';
  @override String get onboardFavAdd => 'Добавить';
  @override String get onboardFavEmpty => 'Пока нет избранного';
  @override String get onboardFavSearchHint => DataSource.lb ? 'Поиск профиля ListenBrainz…' : 'Поиск профиля Last.fm…';
  @override String get onboardFavNoResults => 'Профиль не найден';
  @override String get onboardFavFriendsTitle => DataSource.lb ? 'Ваши друзья на ListenBrainz' : 'Ваши друзья на Last.fm';
  @override String get onboardFavNoFriends => 'На этом аккаунте друзья не найдены';
  @override String get onboardFavSelected => 'Выбранное избранное';
  @override String get onboardDashTitle => 'Ваш обзор';
  @override String get onboardDashSub => 'Выберите, какие разделы показывать на главном экране. Позже вы сможете изменить их в настройках.';
  @override String get onboardStartupTitle => 'Экран запуска';
  @override String get onboardStartupSub => 'Выберите, какая вкладка будет открываться первой при запуске приложения.';
  @override String get onboardPlatformTitle => 'На чём вы слушаете музыку?';
  @override String get onboardPlatformSub => 'Укажите, где вы слушаете музыку. В приложении на страницах треков, исполнителей и альбомов будут показаны только нужные ссылки.';
  @override String get platformLastfm => 'Last.fm';
  @override String get platformSpotify => 'Spotify';
  @override String get platformYtMusic => 'YouTube Music';
  @override String get platformOther => 'Другое / показать всё';
  @override String get settingsMusicPlatform => 'Музыкальная платформа';
  @override String get settingsMusicPlatformSub => 'Показывает на страницах артиста, альбома и трека только ссылки выбранного музыкального сервиса';
  @override String get settingsShowAllPlatformLinks => 'Всегда показывать всё';
  @override String get settingsShowAllPlatformLinksSub => DataSource.lb ? 'Игнорировать фильтр и показывать все ссылки (ListenBrainz, Spotify, YT Music, Web)' : 'Игнорировать фильтр и показывать все ссылки (Last.fm, Spotify, YT Music, Web)';
  @override String get onboardUpdatesTitle => 'Обновления';
  @override String get onboardUpdatesSub => 'Приложение автоматически проверяет, доступна ли новая версия.';
  @override String get onboardPreview => 'Предпросмотр';
  @override String get onboardPreviewButton => 'Кнопка';
  @override String get onboardPreviewOutline => 'Основная кнопка';
  @override String get onboardPreviewText => 'Пример текста';
  @override String get onboardPreviewBubble => 'Пузырь';
  @override String get onboardDisplay => 'Экран';
  @override String get onboardOledTitle => 'Настоящий чёрный OLED';
  @override String get onboardOledSub => 'В тёмном режиме фон становится полностью чёрным, что экономит заряд на экранах OLED.';
  @override String get onboardArtworkColorTitle => 'Цвет из обложки';
  @override String get onboardArtworkColorSub => 'Акцентный цвет приложения автоматически подстраивается под обложку трека, который сейчас играет.';
  @override String get onboardNewsTitle => 'Уведомления о новостях';
  @override String get onboardNewsSub => 'Вы получите уведомление, когда появится новая функция или будет исправлена ошибка.';
  @override String get onboardNewsBadgeTitle => 'Значок новостей';
  @override String get onboardNewsBadgeSub => 'На колокольчике на главном экране появляется точка, когда есть что-то новое для прочтения.';
  @override String get onboardHapticTitle => 'Тактильная отдача';
  @override String get onboardHapticSub => 'Телефон слегка вибрирует при нажатии на кнопки и важные элементы.';
  @override String get onboardRecaps => 'Сводки';
  @override String get onboardDailyRecapTitle => 'Дневная сводка';
  @override String get onboardDailyRecapSub => 'Каждый день получайте краткую сводку того, что вы слушали.';
  @override String get onboardWeeklyRecapTitle => 'Недельная сводка';
  @override String get onboardWeeklyRecapSub => 'Каждую неделю получайте список самых прослушиваемых исполнителей, альбомов и треков.';
  @override String get onboardMilestonesSection => 'Рубежи по скробблам';
  @override String get onboardMilestonesTitle => 'Рубежи';
  @override String get onboardMilestonesSub => 'Уведомление поздравит вас, когда число прослушиваний достигнет круглой отметки.';
  @override String get onboardGrandMilestonesTitle => 'Крупные рубежи';
  @override String get onboardGrandMilestonesSub => 'Когда число прослушиваний достигает очень большой отметки, появляется особое поздравление.';
  @override String get onboardDynamicColorSub => 'Приложение использует цвета ваших обоев. Эта функция доступна начиная с Android 12.';
  @override String get onboardBetaTitle => 'Бета-обновления';
  @override String get onboardBetaSub => 'Получайте тестовые версии раньше всех. В них могут быть ошибки.';
  @override String get notifDetailTitle => 'Уведомление';
  @override String get notifDetailOpenLink => 'Открыть ссылку';
  @override String get settingsCheckingUpdates => 'Проверка обновлений…';
  @override String get settingsTapToDownload => 'Нажмите, чтобы скачать';
  @override String get detailLookingForPreview => 'Поиск превью…';
  @override String get detailPreview30Sec => 'Превью · 30 сек';
  @override String get setupTagline => DataSource.lb ? 'Ваша статистика ListenBrainz, переосмысленная.' : 'Ваша статистика Last.fm, переосмысленная.';
  @override String get setupAnalyseProfile => 'Проанализировать профиль';
  @override String get setupConnecting => 'Подключение…';
  @override String get setupStartAnalysis => 'Начать анализ';
  @override String get setupOr => 'или';
  @override String get setupUsernameLabel => 'Имя пользователя Last.fm';
  @override String get setupApiKeyLabel => 'Ключ API Last.fm';
  @override String get setupApiKeyHint => '16-ричный ключ из 32 символов';
  @override String get setupApiKeyPrivacyNote => 'Ваш ключ хранится только на этом устройстве и никогда не передаётся третьим лицам.';
  @override String get setupRememberMe => 'Запомнить меня';
  @override String get setupGetApiKey => 'Получить бесплатный ключ API';
  @override String get setupWelcomeBanner => 'Добро пожаловать в LastStats!';
  @override String get setupOneTimeImportNote => 'Разовый импорт, следующие запуски будут мгновенными.';
  @override String get dashTapToDownload => 'Нажмите, чтобы скачать.';
  @override String get dashWeekLabel => 'ЭТА НЕДЕЛЯ';
  @override String get dashMonthLabel => 'ЭТОТ МЕСЯЦ';
  @override String get dashYearLabel => 'ЭТОТ ГОД';
  @override String get dashTopArtistLabel => 'Лучший исполнитель';
  @override String get dashTopTrackLabel => 'Лучший трек';
  @override String get dashScrobblesLabel => 'Скробблы';
  @override String get newsTypeFeatures => 'Функции';
  @override String get newsTypeFixes => 'Исправления';
  @override String get newsTypeUpdates => 'Обновления';
  @override String get newsTypeAlerts => 'Оповещения';
  @override String get newsTypeInfo => 'Информация';
  @override String get newsWhatsNew => 'Что нового';
  @override String get newsFilters => 'Фильтры';
  @override String get newsAll => 'Все';
  @override String get newsAnyDate => 'Любая дата';
  @override String get newsNoNewsYet => 'Пока нет новостей';
  @override String get settingsNotifications => 'Уведомления';
  @override String get settingsCache => 'Кэш';
  @override String get settingsCardAppearanceSub => 'Тема, акцент, макет, Material You';
  @override String get settingsCardDashboardSub => 'Изображение заголовка, видимые разделы, карточки статистики';
  @override String get settingsCardStartupSub => 'Вкладка при запуске приложения';
  @override String get settingsCardNotificationsSub => 'Рубежи, дневные и недельные сводки';
  @override String get settingsSync => 'Синхронизация';
  @override String get settingsCardSyncSub => 'Автоматическая фоновая синхронизация скробблов';
  @override String get settingsCardAccountSub => DataSource.lb ? 'Подключённый профиль ListenBrainz, выход' : 'Подключённый профиль Last.fm, выход';
  @override String get settingsCardCacheSub => 'История, изображения, данные API';
  @override String get settingsCardBackupSub => 'Экспорт и восстановление настроек';
  @override String get settingsCardUpdatesSub => 'Проверка новых версий';
  @override String get settingsCardAboutSub => 'Версия, исходный код, авторы';
  @override String get settingsCardFaqSub => 'Скробблинг, платформы, открытый исходный код';
  @override String get settingsRestartNotice => 'Некоторые настройки требуют перезапуска приложения для полного вступления в силу.';
  @override String get syncPageTitle => 'Синхронизация скробблов';
  @override String get syncAutoTitle => 'Автоматическая синхронизация';
  @override String get syncAutoSubtitle => 'Синхронизирует вашу историю в фоне через регулярные интервалы';
  @override String get syncFrequencyLabel => 'Частота';
  @override String get syncFrequencyDaily => 'Раз в день';
  @override String get syncManualTitle => 'Ручная синхронизация';
  @override String get syncNowButton => 'Синхронизировать сейчас';
  @override String get syncInProgress => 'Синхронизация…';
  @override String get syncLastSyncLabel => 'Последняя синхронизация';
  @override String get syncNeverLabel => 'Никогда';
  @override String get syncTotalScrobblesLabel => 'Скробблов в кэше';
  @override String get syncUpToDateMsg => 'История актуальна: новых скробблов для загрузки нет';
  @override String get syncNotifNote => 'Во время полной синхронизации появляется уведомление о ходе выполнения.';
  @override String get pcModeLayout => 'Макет';
  @override String get pcModeNavLayout => 'Макет навигации';
  @override String get pcModeAuto => 'Авто';
  @override String get pcModeSideRail => 'Боковая панель';
  @override String get pcModeBottomBar => 'Нижняя панель';
  @override String get pcModeHintAuto => 'Боковая панель на широких экранах (≥ 720 dp), нижняя панель на узких.';
  @override String get pcModeHintOn => 'Всегда использовать боковую панель навигации, независимо от размера экрана.';
  @override String get pcModeHintOff => 'Всегда использовать нижнюю панель навигации, независимо от размера экрана.';
  @override String get aboutTagline => DataSource.lb ? 'Ваш спутник по статистике ListenBrainz' : 'Ваш спутник по статистике Last.fm';
  @override String get aboutAppInfo => 'Информация о приложении';
  @override String get aboutScrobbleDownloader => 'Загрузчик скробблов';
  @override String get aboutScrobbleDownloaderSub => 'Скачайте всю историю скробблов и сохраните её в файл';
  @override String get aboutPoweredBy => 'Работает на';
  @override String get aboutImageDisclaimer => 'Изображения исполнителей, альбомов и треков автоматически загружаются из этих источников и иногда могут быть неверными или не соответствовать содержимому.';
  @override String get aboutFooter => 'Сделано с ❤️ · Не связано с Last.fm';
  @override String get updatesCurrentVersion => 'Текущая версия';
  @override String get updatesBetaTitle => 'Бета-обновления';
  @override String get updatesBetaSub => 'Ранний доступ к предварительным версиям';
  @override String get backupWhatsIncluded => 'Что включено';
  @override String get backupDownloadFile => 'Скачивает файл .json';
  @override String get backupChooseFile => 'Выбрать файл резервной копии';
  @override String get backupFileSaved => 'Резервная копия сохранена';
  @override String get backupFileSaveFailed => 'Не удалось сохранить файл резервной копии. Проверьте, что достаточно свободного места и у приложения есть доступ к папке, затем повторите попытку.';
  @override String get setupRestoreBackup => 'Восстановить резервную копию';
  @override String get setupRestoreBackupSub => 'Восстановите аккаунт и настройки из файла резервной копии в формате .json.';
  @override String get backupRestoreKeysTitle => 'Восстановить ключи API';
  @override String get backupRestoreKeysDesc => 'Выберите, какие ключи Last.fm восстановить из этой резервной копии.';
  @override String get backupRestoreApiKeyLabel => 'Ключ API';
  @override String get backupRestoreSecretKeyLabel => 'Секретный ключ';
  @override String get backupIncludeFoldersLabel => 'Включить папки';
  @override String get backupIncludeFoldersDesc => 'Сохраняет ваши папки с треками и их содержимое.';
  @override String get backupIncludeKeysDesc => 'Включить ключи в экспортируемый файл';

  @override String get backupIncludeThemesLabel => 'Экспортировать темы';
  @override String get backupIncludeThemesDesc => 'Позволяет поделиться только внешним видом (цвета, стиль) с кем-то ещё.';

  @override String get backupAutoTitle => 'Автоматическое резервное копирование';
  @override String get backupAutoEnableLabel => 'Включить автоматическое резервное копирование';
  @override String get backupAutoEnableDesc => 'Самостоятельно сохраняет резервную копию с выбранным ниже интервалом.';
  @override String get backupAutoFreqLabel => 'Частота';
  @override String get backupAutoFreqDaily => 'Каждый день';
  @override String get backupAutoFreqWeekly => 'Каждую неделю';
  @override String get backupAutoFreqMonthly => 'Каждый месяц';
  @override String get backupAutoFreqYearly => 'Каждый год';
  @override String get backupAutoFolderLabel => 'Папка для резервных копий';
  @override String get backupAutoFolderDefault => 'Папка приложения по умолчанию';
  @override String backupAutoNextLabel(String date) => 'Следующая копия: $date';  @override String get backupIncludeScrobblesLabel => 'Включить всю историю';
  @override String get backupIncludeScrobblesDesc => 'Добавляет все прослушанные треки с самого начала (может быть большим).';

  @override String get backupScrobblesSlowWarning => 'Это может занять некоторое время и медленнее обычной резервной копии.';  @override String backupExportedOn(String date) => 'Резервная копия от $date';
  @override String get backupScrobblesErrorTitle => 'Ошибка в истории';
  @override String get backupScrobblesErrorDesc => 'Похоже, некоторые годы истории повреждены в этом файле. Что вы хотите сделать?';
  @override String get backupScrobblesKeepAnyway => 'Продолжить в любом случае';
  @override String get backupScrobblesCancel => 'Отменить историю';
  @override String get backupScrobblesSkipRefetch => 'Пропустить и загрузить заново онлайн';  @override String get settingsCrashLog => 'Журнал ошибок';
  @override String get backupCrashLogDesc => 'Записывает ошибки приложения — полезно при сообщении о баге.';
  @override String get backupCrashLogShare => 'Поделиться журналом';
  @override String get backupCrashLogClear => 'Очистить журнал';
  @override String get backupCrashLogEmpty => 'Ошибок не зафиксировано';
  @override String get backupCrashLogCleared => 'Журнал очищен';
  @override String get backupCrashLogClearConfirm => 'Очистить журнал ошибок?';
  @override String get faqSectionLabel => 'Часто задаваемые вопросы';
  @override String get backupOverwriteWarning => 'Восстановление резервной копии перезапишет ваши текущие настройки.';
  @override String get faqOpenSourceBadge => 'LastStats, бесплатный проект с открытым исходным кодом, созданный SanoBld с ❤️.';
  @override String get cacheUnlimited => 'Без ограничений';
  @override String get cacheTotalUsed => 'Всего использовано';
  @override String get cacheScrobblesShort => 'Скробблы';
  @override String get restartHintFeatures => 'Некоторым функциям может потребоваться перезапуск приложения для вступления в силу.';
  @override String get reorderCardsTitle => 'Изменить порядок карточек';
  @override String get commonSave => 'Сохранить';
  @override String get dashFallbackWhenNoMusic => 'Когда музыка не играет';
  @override String get dashFallbackChooseDisplay => 'Выберите, что показывать в качестве фона вместо этого';
  @override String get dashFallbackPeriodLabel => 'Период для показанного №1';
  @override String get fallbackPeriod1Week => '1 неделя';
  @override String get fallbackPeriod1Month => '1 месяц';
  @override String get fallbackPeriodAllTime => 'Всё время';
  @override String get fallbackTypeNothing => 'Ничего';
  @override String get fallbackTypeTopTrack => 'Лучший трек';
  @override String get fallbackTypeTopAlbum => 'Лучший альбом';
  @override String get fallbackTypeTopArtist => 'Лучший исполнитель';
  @override String get fallbackTypeCustomImage => 'Своё изображение';
  @override String get fallbackWillShowCustomUrl => 'Будет показано: URL своего изображения';
  @override String get dashAnimationBlurSection => 'Анимация и размытие';
  @override String get dashMusicAnimationTitle => 'Анимированный фон музыки';
  @override String get dashMusicAnimationSub => 'Во время воспроизведения изображение шапки становится живым фоном: размытие, плавающие цвета и мягкое «дыхание».';
  @override String get dashMusicAnimationInfo => 'В этом режиме размытие автоматическое (ползунок не действует). Если включена видеообложка, она играет поверх, а фон ставится на паузу.';
  @override String get settingsTopAlbumsSection => 'Топ альбомов';
  @override String get dashRecentPlaysLabel => 'Недавние прослушивания';
  @override String get dashStatCardsSectionLabel => 'Карточки статистики';
  @override String get dashStatCardsHeading => 'Карточки статистики';
  @override String get dashStatCardsSub => 'Выберите и упорядочьте карточки, показанные в блоке статистики.';
  @override String get settingsDashboardChartSection => 'График панели';
  @override String get dashChartCalendarLabel => 'Календарь прослушиваний';
  @override String get dashChartMonthlyLabel => 'Столбцы по месяцам';
  @override String get settingsDisplayNameSection => 'Своё имя';
  @override String get settingsDisplayNameLabel => 'Как вас называть?';
  @override String get settingsDisplayNameHint => 'Например, Noham — оставьте пустым, чтобы использовать имя аккаунта';
  @override String get newsSearchHint => 'Поиск по новостям…';
  @override String get aboutOpenSourceLibs => 'Библиотеки с открытым кодом';
  @override String get aboutOpenSourceLibsSub => 'Все пакеты Flutter, использованные для создания приложения.';
  @override String get aboutLicenseSection => 'Лицензия';
  @override String get aboutLicenseText => 'Этот проект выпущен под лицензией GNU GPL v3: вы можете свободно использовать, изменять и распространять его при условии, что производные работы останутся открытыми под той же лицензией и будет указано моё имя.';
  @override String get aboutLicenseLink => 'Посмотреть полную лицензию';
  @override String get languageAiNote => 'Переводы созданы с помощью ИИ и могут содержать неточности.';
  @override String get aboutAiDevNote => 'ИИ также использовался при разработке этого приложения.';
  @override String get notifWorkManagerInfo => 'Уведомления работают в фоне через WorkManager. Приложение не обязательно должно быть открыто. Требуется подключение к интернету.';
  @override String get notifIntervalTitle => 'Каждые X скробблов';
  @override String get notifIntervalSubtitle => 'Уведомление каждый раз, когда набирается заданное число скробблов';
  @override String get notifRecapsSection => 'Сводки прослушивания';
  @override String get notifDailyRecapSubtitle => 'Количество скробблов + топ исполнитель за день';
  @override String get notifWeeklyRecapSubtitle => 'Количество скробблов + топ исполнитель за неделю';
  @override String get notifNewsSection => 'Новости';
  @override String get notifSyncSection => 'Синхронизация';
  @override String get notifSyncTitle => 'Уведомления о синхронизации';
  @override String get notifSyncSubtitle => 'Оповещать по завершении синхронизации истории';
  @override String get notifSyncDetailTitle => 'Детали прогресса';
  @override String get notifSyncDetailSubtitle => 'Показывать прогресс в реальном времени (текущий год, счётчик) во время синхронизации';
  @override String get notifNewsSubtitle => 'Получайте уведомления о новых функциях, исправлениях и анонсах';
  @override String get notifBadgeOnDashboard => 'Значок на обзоре';
  @override String get notifBadgeSubtitle => 'Показывает точку на колокольчике новостей, если есть непрочитанные объявления';
  @override String get notifTestLabel => 'Тест';
  @override String get notifPermissionDisabledTitle => 'Уведомления отключены';
  @override String get notifPermissionDisabledBody => 'Разрешите уведомления в настройках системы, чтобы LastStats мог присылать итоги, достижения и новости.';
  @override String get notifGrantPermission => 'Предоставить разрешение';
  @override String get notifThresholdIntro => 'Вы получите особое уведомление на каждом из этих рубежей:';
  @override String get notifIntervalDescription => 'Вы будете получать уведомление каждый раз, когда наберётся X новых скробблов';
  @override String get notifCustomValueLabel => 'Своё значение';
  @override String get notifTimeNotifyAt => 'Уведомлять в';
  @override String get notifDayOfWeek => 'День недели';
  @override String get notifSendTest => 'Отправить тестовое уведомление';
  @override String get notifSentCheckBar => 'Проверьте панель уведомлений!';
  @override String get notifMakeSureWorks => 'Проверьте, что уведомления нормально работают на вашем телефоне.';
  @override String get notifSentBang => 'Отправлено!';
  @override String get notifSendButton => 'Отправить';
  @override String get apVisualStyle => 'Визуальный стиль';
  @override String get apStyleDefault => 'По умолчанию';
  @override String get apNothingAccentLabel => 'Акцент';
  @override String get apNothingClassic => 'Классический';
  @override String get apRedOnlyDesc => 'Только красный';
  @override String get apNothingMixed => 'Смешанный';
  @override String get apRedYellowDesc => 'Красный + жёлтые акценты';
  @override String get apNothingActiveBanner => 'Активен стиль Nothing OS. Акцент, динамический цвет и цвет из музыки отключены.';
  @override String get apNothingOledInherent => 'Тёмный режим Nothing уже является настоящим чёрным OLED. Переключатель OLED не нужен.';
  @override String get apOledTitle => 'Тема настоящего чёрного OLED';
  @override String get apOledBuiltIntoNothing => 'Встроено в тёмный режим Nothing';
  @override String get apOledPureBlack => 'Абсолютно чёрный фон при включённом тёмном режиме';
  @override String get apCustomColorTooltip => 'Свой цвет';
  @override String get apColorWhenNothingPlays => 'Цвет, когда ничего не играет';
  @override String get apColorWhenNothingPlaysSub => 'Акцент, используемый пока не скробблится ни один трек';
  @override String get apKeepLastArtworkTitle => 'Сохранять последний цвет обложки';
  @override String get apKeepLastArtworkSub => 'Сохранять последний цвет обложки вместо сброса, когда ничего не играет';
  @override String get apDetailPagesSection => 'Страницы деталей';
  @override String get apArtworkColorTheme => 'Тема цвета обложки';
  @override String get apArtworkColorThemeSub => 'Страницы деталей подстраивают цвета под основной цвет обложки';
  @override String get apNavBarSection => 'Панель навигации';
  @override String get apShowTabLabels => 'Показывать подписи вкладок';
  @override String get apShowTabLabelsSub => 'Показывать названия вкладок под значками на нижней панели';
  @override String get apInteractionsSection => 'Взаимодействия';
  @override String get apHapticFeedbackSub => 'Вибрация при нажатиях, выборе и жестах';
  @override String get acctRemoveTitle => 'Удалить аккаунт?';
  @override String get acctRemoveAction => 'Удалить';
  @override String get acctAlreadyAddedOrFull => 'Этот аккаунт уже добавлен, или список заполнен.';
  @override String get acctLogoutAllBody => 'Все аккаунты будут удалены. Вы вернётесь на экран настройки.';
  @override String get acctActive => 'Активен';
  @override String get acctTapSwitchToActivate => 'Нажмите «Переключить», чтобы активировать';
  @override String get acctSwitch => 'Переключить';
  @override String get acctAddAnAccount => 'Добавить аккаунт';
  @override String get acctApiKeyInfo => 'Каждый аккаунт может использовать другой ключ API или тот же самый. Найти ключ API можно на last.fm/api/accounts.';
  @override String get acctLastfmProfileSection => 'Профиль Last.fm';
  @override String get acctViewOnLastfm => 'Посмотреть на Last.fm';
  @override String get acctDangerZone => 'Опасная зона';
  @override String get acctLogoutAllSub => 'Удаляет все аккаунты и возвращает на экран настройки.';
  @override String get acctUsernameRequired => 'Требуется имя пользователя.';
  @override String get acctApiKeyRequired => 'Требуется ключ API.';
  @override String get acctUsernameLabel => 'Имя пользователя Last.fm';
  @override String get acctSameApiKey => 'Тот же ключ API, что и у активного аккаунта';
  @override String get acctApiKeyLabel => 'Ключ API';
  @override String get acctAdd => 'Добавить';
  @override String get languageChangeNote => 'Язык меняется мгновенно во всём приложении.';
  @override String get dashTotalScrobblesLabel => 'Всего скробблов';
  @override String get dashMemberSinceLabel => 'Участник с';
  @override String get dashCountryLabel => 'Страна';
  @override String get dashArtistWeekLabel => 'Исполнитель №1 (неделя)';
  @override String get dashAlbumWeekLabel => 'Альбом №1 (неделя)';
  @override String get dashTrackWeekLabel => 'Трек №1 (неделя)';
  @override String get dashUniqueArtistsLabel => 'Уникальных исполнителей';
  @override String get dashUniqueTracksLabel => 'Уникальных треков';
  @override String get dashUniqueAlbumsLabel => 'Уникальных альбомов';
  @override String get dashThisWeekLabel => 'На этой неделе';
  @override String get dashDayUnitShort => 'д';
  @override String get setupEnableFavorites      => 'Включить избранное (необязательно)';
  @override String get setupFavoritesExplain     => 'Секретный ключ позволяет приложению добавлять трек в избранное или убирать его прямо в вашем аккаунте Last.fm.';
  @override String get setupSecretKeyLabel       => 'Секретный ключ Last.fm';
  @override String get favConnectInvalidSecret   => 'Секретный ключ должен содержать 32 символа.';
  @override String get favConnectDialogTitle     => 'Авторизовать избранное';
  @override String get favConnectDialogBody      => 'Авторизуйте приложение на странице Last.fm, открытой в браузере, затем вернитесь сюда и подтвердите.';
  @override String get favConnectDialogConfirm   => 'Я авторизовал(а)';
  @override String get favConnectSuccess         => 'Избранное успешно включено!';
  @override String get favConnectError           => 'Не удалось включить избранное. Проверьте, что секретный ключ указан верно и вы разрешили доступ LastStats в Last.fm, затем повторите попытку.';
  @override String get acctApiKeysSection        => 'Ключи API';
  @override String get acctSecretKeyLabel        => 'Секретный ключ';
  @override String get acctSecretKeyNotSet       => 'Не задан';
  @override String get acctFavoritesExplain      => 'Секретный ключ позволяет добавлять (или убирать) треки из избранного прямо на Last.fm.';
  @override String get acctConnectFavorites      => 'Включить избранное';
  @override String get acctDisconnectFavorites   => 'Отключить избранное';
  @override String get settingsFavoritesSection    => 'Избранное';
  @override String get settingsFavoritesSectionSub => 'Показывает количество избранного в статистике';
  @override String get settingsFavoritesNeedsKey   => 'Добавьте секретный ключ в разделе «Аккаунт», чтобы включить';
  @override String get favSectionTitle           => 'Избранное';
  @override String get commonSeeMore             => 'Показать больше';
  @override String get favPageTitle              => 'Мои избранные';
  @override String get favSearchHint             => 'Поиск трека или исполнителя';
  @override String get favEmpty                  => 'Избранного пока нет. Нажмите на сердце у трека, чтобы добавить его.';
  @override String get settingsLovedBadgeTitle => 'Скромный значок сердца';
  @override String get settingsLovedBadgeSub   => 'Показывает маленькое сердце у избранных треков в недавних, истории и поиске';
  @override String get favSortRecent   => 'Недавние';
  @override String get favSortOldest   => 'Старые';
  @override String get favSortArtistAz => 'Исполнитель А-Я';
  @override String get favSortTitleAz  => 'Название А-Я';
  @override String get favFolderSortCustom => 'Вручную';
  @override String get favFoldersAll => 'Все';
  @override String get favFolderNew => 'Новая папка';
  @override String get favFolderNamePlaceholder => 'Название папки';
  @override String get favFolderCustomEmojiTitle => 'Выберите эмодзи';
  @override String get favFolderCustomEmojiHelper => 'Только один эмодзи, без текста.';
  @override String get favFolderDescPlaceholder => 'Описание (необязательно)';
  @override String get favFolderRecentlyPlayed => 'Недавно прослушано';
  @override String get favFolderCreate => 'Создать';
  @override String get favFolderEdit => 'Изменить папку';
  @override String get favFolderDelete => 'Удалить';
  @override String get favFolderDeleteConfirm => 'Удалить эту папку? Треки больше не будут в ней распределены.';
  @override String get favFolderAssignTitle => 'Добавить в папку';
  @override String get favFolderEmoji => 'Эмодзи';
  @override String get favFolderColor => 'Цвет';
  @override String get favFolderSave => 'Сохранить';
  @override String get favFolderEmpty => 'Эта папка пуста. Удерживайте сердце у трека, чтобы добавить его сюда.';
  @override String get rankingsWholeYear       => 'Весь год';
  @override String get chartsExportGeneratedOn => 'создано';
  @override String get faqQ1 => 'Скробблит ли LastStats мою музыку?';
  @override String get faqA1 => DataSource.lb ? 'Нет. LastStats, это приложение для визуализации: оно показывает скробблы, уже записанные в вашем аккаунте ListenBrainz, но само ничего не записывает.\n\nЧтобы автоматически скробблить музыку, используйте специальное приложение, например Pano Scrobbler (доступно на Android).' : 'Нет. LastStats, это приложение для визуализации: оно показывает скробблы, уже записанные в вашем аккаунте Last.fm, но само ничего не записывает.\n\nЧтобы автоматически скробблить музыку, используйте специальное приложение, например Pano Scrobbler (доступно на Android).';
  @override String get faqQ3 => 'Работает ли приложение на macOS или других платформах?';
  @override String get faqA3 => 'LastStats разрабатывается и тестируется на Android. Работа на других платформах (macOS, Windows, Linux…) не проверена, возможны ошибки или неожиданное поведение.';
  @override String get faqQ4 => 'Является ли LastStats открытым исходным кодом?';
  @override String get faqA4 => 'Да! Исходный код свободно доступен на GitHub. Проект независимый, сделан с любовью SanoBld. Не стесняйтесь вносить вклад, сообщать об ошибках или просто поставить звездочку ⭐.';
  @override String get faqQ5 => 'Где хранятся мои данные?';
  @override String get faqA5 => DataSource.lb ? 'Только на вашем устройстве. У LastStats нет сервера: скробблы кэшируются локально для быстрого доступа, а данные для входа в ListenBrainz также хранятся локально. Ничего не отправляется никуда, кроме официального API ListenBrainz.' : 'Только на вашем устройстве. У LastStats нет сервера: скробблы кэшируются локально для быстрого доступа, а данные для входа в Last.fm также хранятся локально. Ничего не отправляется никуда, кроме официального API Last.fm.';
  @override String get faqQ6 => 'Как включить избранное?';
  @override String get faqA6 => 'В Last.fm откройте «Настройки» > «Аккаунт» и введите свой секретный ключ (он указан рядом с ключом API на last.fm/api/accounts). В ListenBrainz добавлять ничего не нужно: достаточно токена. После подключения вы сможете добавлять треки в избранное прямо из приложения.';
  @override String get faqQ7 => '\u0427\u0442\u043e \u0442\u0430\u043a\u043e\u0435 \u00abscrobble\u00bb?';
  @override String get faqA7 => DataSource.lb ? 'Scrobble \u2014 \u044d\u0442\u043e \u0442\u0440\u0435\u043a, \u0437\u0430\u0444\u0438\u043a\u0441\u0438\u0440\u043e\u0432\u0430\u043d\u043d\u044b\u0439 \u043a\u0430\u043a \u043f\u0440\u043e\u0441\u043b\u0443\u0448\u0430\u043d\u043d\u044b\u0439 \u043d\u0430 \u0432\u0430\u0448\u0435\u043c \u0430\u043a\u043a\u0430\u0443\u043d\u0442\u0435 ListenBrainz \u2014 \u044d\u0442\u043e \u0441\u043e\u0431\u0441\u0442\u0432\u0435\u043d\u043d\u044b\u0439 \u0442\u0435\u0440\u043c\u0438\u043d ListenBrainz \u0434\u043b\u044f \u00ab\u0437\u0430\u0441\u0447\u0438\u0442\u0430\u043d\u043d\u043e\u0433\u043e \u043f\u0440\u043e\u0441\u043b\u0443\u0448\u0438\u0432\u0430\u043d\u0438\u044f\u00bb. \u0412\u0441\u0435 \u0432\u0430\u0448\u0438 \u0438\u0442\u043e\u0433\u0438 (\u0442\u043e\u043f \u0438\u0441\u043f\u043e\u043b\u043d\u0438\u0442\u0435\u043b\u0435\u0439, \u0441\u0442\u0430\u0442\u0438\u0441\u0442\u0438\u043a\u0430 \u0438 \u0442.\u0434.) \u043e\u0441\u043d\u043e\u0432\u0430\u043d\u044b \u043d\u0430 \u043d\u0451\u043c.' : 'Scrobble \u2014 \u044d\u0442\u043e \u0442\u0440\u0435\u043a, \u0437\u0430\u0444\u0438\u043a\u0441\u0438\u0440\u043e\u0432\u0430\u043d\u043d\u044b\u0439 \u043a\u0430\u043a \u043f\u0440\u043e\u0441\u043b\u0443\u0448\u0430\u043d\u043d\u044b\u0439 \u043d\u0430 \u0432\u0430\u0448\u0435\u043c \u0430\u043a\u043a\u0430\u0443\u043d\u0442\u0435 Last.fm \u2014 \u044d\u0442\u043e \u0441\u043e\u0431\u0441\u0442\u0432\u0435\u043d\u043d\u044b\u0439 \u0442\u0435\u0440\u043c\u0438\u043d Last.fm \u0434\u043b\u044f \u00ab\u0437\u0430\u0441\u0447\u0438\u0442\u0430\u043d\u043d\u043e\u0433\u043e \u043f\u0440\u043e\u0441\u043b\u0443\u0448\u0438\u0432\u0430\u043d\u0438\u044f\u00bb. \u0412\u0441\u0435 \u0432\u0430\u0448\u0438 \u0438\u0442\u043e\u0433\u0438 (\u0442\u043e\u043f \u0438\u0441\u043f\u043e\u043b\u043d\u0438\u0442\u0435\u043b\u0435\u0439, \u0441\u0442\u0430\u0442\u0438\u0441\u0442\u0438\u043a\u0430 \u0438 \u0442.\u0434.) \u043e\u0441\u043d\u043e\u0432\u0430\u043d\u044b \u043d\u0430 \u043d\u0451\u043c.';
  @override String get faqQ8 => '\u041a\u0430\u043a \u0440\u0430\u0431\u043e\u0442\u0430\u044e\u0442 \u0443\u0440\u043e\u0432\u043d\u0438 \u0438 \u0434\u043e\u0441\u0442\u0438\u0436\u0435\u043d\u0438\u044f?';
  @override String get faqA8 => '\u0423\u0440\u043e\u0432\u0435\u043d\u044c \u0430\u043a\u043a\u0430\u0443\u043d\u0442\u0430 \u0440\u0430\u0441\u0442\u0451\u0442 \u0432\u043c\u0435\u0441\u0442\u0435 \u0441 \u043e\u0431\u0449\u0438\u043c \u0447\u0438\u0441\u043b\u043e\u043c scrobble (\u043c\u0430\u043a\u0441\u0438\u043c\u0430\u043b\u044c\u043d\u043e\u0433\u043e \u0443\u0440\u043e\u0432\u043d\u044f \u043d\u0435\u0442). \u041a\u0430\u0440\u0442\u043e\u0447\u043a\u0438 \u0442\u0430\u043a\u0436\u0435 \u043f\u043e\u043b\u0443\u0447\u0430\u044e\u0442 \u0440\u0430\u043c\u043a\u0443 (\u0431\u0440\u043e\u043d\u0437\u0430 \u2192 \u043f\u0435\u0440\u0435\u043b\u0438\u0432\u0447\u0430\u0442\u0430\u044f) \u0432 \u0437\u0430\u0432\u0438\u0441\u0438\u043c\u043e\u0441\u0442\u0438 \u043e\u0442 \u0447\u0438\u0441\u043b\u0430 \u043f\u0440\u043e\u0441\u043b\u0443\u0448\u0438\u0432\u0430\u043d\u0438\u0439 \u044d\u0442\u043e\u0433\u043e \u0438\u0441\u043f\u043e\u043b\u043d\u0438\u0442\u0435\u043b\u044f/\u0442\u0440\u0435\u043a\u0430/\u0430\u043b\u044c\u0431\u043e\u043c\u0430. \u0412\u0441\u0451 \u0432\u044b\u0447\u0438\u0441\u043b\u044f\u0435\u0442\u0441\u044f \u0430\u0432\u0442\u043e\u043c\u0430\u0442\u0438\u0447\u0435\u0441\u043a\u0438 \u0438\u0437 \u0443\u0436\u0435 \u0437\u0430\u043a\u044d\u0448\u0438\u0440\u043e\u0432\u0430\u043d\u043d\u043e\u0439 \u043b\u043e\u043a\u0430\u043b\u044c\u043d\u043e\u0439 \u0441\u0442\u0430\u0442\u0438\u0441\u0442\u0438\u043a\u0438, \u0431\u0435\u0437 \u0434\u043e\u043f\u043e\u043b\u043d\u0438\u0442\u0435\u043b\u044c\u043d\u044b\u0445 \u0441\u0435\u0442\u0435\u0432\u044b\u0445 \u0437\u0430\u043f\u0440\u043e\u0441\u043e\u0432.';
  @override String get faqQ9 => 'Как работает режим энергосбережения?';
  @override String get faqA9 => 'Режим энергосбережения снижает активность приложения, чтобы экономить заряд: отключается параллакс при наклоне, частота обновления экрана ограничивается примерно 60 Гц, фоновые обновления выполняются реже, а анимированные обложки и блик на значках приостанавливаются. Изображения, экспорт и карточки для публикации сохраняют полное качество.\n\nВы можете включить его постоянно, привязать к системному режиму экономии заряда или включать при падении заряда ниже выбранного уровня. Он находится в разделе «Настройки» > Экономия заряда.';
  @override String get faqQ10 => 'Как сделать резервную копию или восстановить данные?';
  @override String get faqA10 => 'Откройте «Настройки» > «Резервная копия». Вы можете экспортировать файл резервной копии (с вашим ключом Last.fm или токеном ListenBrainz либо без них) и позже импортировать его на этом или другом устройстве.';
  @override String get faqQ11 => 'Работает ли приложение офлайн?';
  @override String get faqA11 => 'Да, отчасти. Уже загруженная статистика остаётся доступной офлайн благодаря локальному кешу, но для получения новых скробблов нужно подключение.';
  @override String get faqQ12 => 'Можно ли сменить аккаунт или сервис?';
  @override String get faqA12 => 'Да. В разделе «Настройки» > «Аккаунт» выйдите и войдите снова с другим именем пользователя либо выберите другой сервис (Last.fm или ListenBrainz) на экране входа. Локальный кэш сбрасывается автоматически, чтобы данные никогда не смешивались.';
  @override String get faqQ13 => 'Как настроить уведомления?';
  @override String get faqA13 => 'В разделе Настройки > Уведомления можно включить оповещение о завершении синхронизации, выбрать, как часто оно появляется, или полностью отключить уведомления.';
  @override String get faqQ14 => 'Обложки не появляются или грузятся бесконечно. Что делать?';
  @override String get faqA14 => 'Очистите кэш в приложении (Настройки > Кэш), затем в Android (Настройки > Приложения > LastStats > Хранилище > Очистить кэш). Если изображений всё ещё нет, сделайте резервную копию (Настройки > Резервная копия), удалите и переустановите приложение, затем восстановите копию.';
  @override String get settingsPlatformDisabledByShowAll => 'Отключено: все ссылки уже отображаются.';
  @override String get commonInDevelopment => 'В разработке';
  @override String get commonSeeLess => 'Свернуть';
  @override String get commonShare => 'Поделиться';
  @override String get newsCustomDate => 'Свой период';
  @override String get aboutShortcuts => 'Горячие клавиши';
  @override String get aboutShortcutsSub => 'Доступны на ПК / большом экране';
  @override String get shortcutSwitchTabs => 'Переключение вкладок';
  @override String get shortcutSearch => 'Поиск';
  @override String get shortcutClose => 'Закрыть карточку';
  @override String get shortcutRefresh => 'Обновить';
  @override String get aboutDiscord => 'Присоединиться к Discord';
  @override String get aboutDiscordSub => 'Общение, предложения и анонсы в реальном времени';

  @override String globalListeners(String count) => '$count слушателей во всём мире';
  @override String historyScrobbles(int n) => '$n скробблов';
  @override String historyArtistsCount(int n) => '$n исполнителей';
  @override String historyAlbumsCount(int n) => '$n альбомов';
  @override List<String> get months => const ['', 'янв', 'фев', 'мар', 'апр', 'май', 'июн', 'июл', 'авг', 'сен', 'окт', 'ноя', 'дек'];
  @override String dayLabel(DateTime d) {
    const days = ['понедельник','вторник','среда','четверг','пятница','суббота','воскресенье'];
    const months = ['','января','февраля','марта','апреля','мая','июня','июля','августа','сентября','октября','ноября','декабря'];
    return '${d.day} ${months[d.month]} ${d.year}, ${days[d.weekday - 1]}';
  }
  @override String memberSince(String date) => 'Участник с $date';
  @override String settingsUpdateAvailable(String v) => 'Доступна v$v';
  @override String settingsUpdateBanner(String v) => 'Обновление v$v';
  @override String setupWelcome(String username) => 'Добро пожаловать, $username!';
  @override String setupScrobblesToImport(String c) => '$c скробблов для импорта';
  @override String dashUpdateTitle(String version, bool isBeta) =>
      '${isBeta ? "Бета-" : "Новое "}обновление: v$version';
  @override String newsItemsCount(int n) => '$n ${n > 1 ? "записей" : "запись"}';
  @override String syncFrequencyHours(int h) => 'Каждые $h ч';
  @override String syncNewScrobblesFound(int n) => n == 0 ? 'Новых скробблов нет' : 'Найдено новых скробблов: $n';
  @override String updatesPublishedOn(String date) => 'Опубликовано $date';
  @override String fallbackWillShow(String detail) => 'Будет показано: $detail';
  @override String acctRemoveBody(String username) => 'Удалить @$username из ваших аккаунтов?';
  @override String acctAddedSuccess(String username) => '@$username успешно добавлен.';
  @override String acctMyAccounts(int count, int max) => 'Мои аккаунты ($count/$max)';
  @override String acctSlotsRemaining(int n) => 'Осталось мест: $n';
  @override String acctMaxReached(int max) => 'Достигнут максимум в $max аккаунтов.';
  @override List<String> get weekdaysShort => const ['Пн', 'Вт', 'Ср', 'Чт', 'Пт', 'Сб', 'Вс'];
  @override List<String> get weekdaysNarrow => const ['П', 'В', 'С', 'Ч', 'П', 'С', 'В'];
  @override String get weekAbbrev => 'Н';
  @override List<String> get notifThresholdMessages => const [
    'Ваши первые 1000 скробблов. Путешествие начинается. 🎵',
    'Вы достигли пятизначного числа! 🎉',
    'Вы настоящий музыкальный фанат. 🔥',
    'Миллион скробблов. Это легендарно. 🎸',
  ];
  @override String get achvTitle => 'Достижения';
  @override String achvUnlocked(int unlocked, int total) => '$unlocked / $total разблокировано';
  @override String get achvCatListening => 'Прослушивание';
  @override String get achvCatArtists => 'Артисты';
  @override String get achvCatAlbums => 'Альбомы';
  @override String get achvCatLoyalty => 'Верность';
  @override String get achvDescListening => 'Всего прослушанных треков (скроббл), по всем исполнителям.';
  @override String get achvDescArtists => 'Количество разных исполнителей, прослушанных хотя бы раз.';
  @override String get achvDescAlbums => 'Количество разных альбомов, прослушанных хотя бы раз.';
  @override String get achvDescLoyalty => DataSource.lb ? 'Как давно существует аккаунт ListenBrainz.' : 'Как давно существует аккаунт Last.fm.';
  @override String get achvCatTracks => 'Треки';
  @override String get achvDescTracks => 'Количество разных прослушанных треков.';
  @override String get achvCatPace => 'Темп';
  @override String get achvDescPace => 'Среднее число скробблов в неделю.';
  @override String get achvCatStreak => 'Серия';
  @override String get achvDescStreak => 'Самая длинная серия дней подряд хотя бы с одним прослушиванием.';
  @override String get achvCatMarathon => 'Марафон';
  @override String get achvDescMarathon => 'Наибольшее число прослушиваний за один день.';
  @override String get achvCatSocial => 'Общение';
  @override String get achvDescSocial => 'Количество добавленных друзей или профилей.';
  @override String get achvCatComparisons => 'Сравнения';
  @override String get achvDescComparisons => 'Количество выполненных сравнений музыкальных вкусов.';
  @override String get achvUnlockedBadge => 'Открыто';
  @override String get achvLockedBadge => 'Заблокировано';
  @override String get dashRecap => 'Итоги';
  @override String get recapDay => 'Сегодня';
  @override String get recapWeek => 'На этой неделе';
  @override String get recapMonth => 'В этом месяце';
  @override String get recapScrobbles => 'скробблов';
  @override String get recapArtists => 'Исполнители';
  @override String get recapTracks => 'Треки';
  @override String get recapTopArtist => 'Исполнитель';
  @override String get recapTopTrack => 'Трек';
  @override String get recapTopAlbum => 'Альбом';
  @override String get recapAvgDay => 'Ср/день';
  @override String get recapNoData => 'За этот период прослушиваний нет.';
  @override String get recapSeeFull => 'Смотреть полные итоги';
  @override String get recapTop10 => 'Топ 10';

  // ── Discover filters ─────────────────────────────────────────────────────
  @override String get discoverSmartTitle => 'Сначала самый полезный фильтр';
  @override String get discoverSmartSub => 'С учётом времени, дня и того, чем вы пользуетесь чаще всего';
  @override String get discoverForYou => 'Для вас';
  @override String get discoverGlobalTrends => 'Мировые тренды';
  @override String get discoverSrcForyou => 'Ваш микс';
  @override String get discoverSrcOnthisday => 'В этот день';
  @override String get discoverSrcFresh => 'В этом месяце';
  @override String get discoverSrcGenre => 'Ваши жанры';
  @override String get discoverSrcDeeper => 'Скрытые жемчужины';
  @override String get discoverSrcForgotten => 'Забытые';
  @override String get discoverSrcAlbums => 'Альбомы';
  @override String get discoverSrcCountry => 'Ваша страна';
  @override String get discoverTracks => 'Треки';
  @override String get discoverArtists => 'Исполнители';
  @override String get discoverWeek => 'неделя';
  @override String get discoverMonth => 'месяц';
  @override String get discoverYear => 'год';
  @override String get discoverNothing => 'Пока ничего нет';
  @override String discoverLike(String names) => 'Как $names';
  @override String get dashReorderSections => 'Изменить порядок разделов';
  @override String get dashInfiniteTitle => 'Бесконечная прокрутка';
  @override String get dashInfiniteSub => '«Открытия» идут по кругу и предлагают всё новое';
  @override String get dashDiscoverTitle => 'Открытия';
  @override String get dashDiscoverSub => 'Музыкальные идеи, которые можно листать';
  @override String get dashSortButton => 'Сортировка';
  @override String get dashSortDone => 'Готово';
  @override String get dashSortHint => 'Перетащите, чтобы изменить порядок';
  @override String get dashSortSmartNote => 'Умная сортировка включена, поэтому порядок может меняться в зависимости от момента.';
  @override String get dashSeparateRow => 'Отдельной строкой';
  @override String dashFiltersOf(String group) => 'Фильтры раздела «$group»';
  @override String get apShapeSingle => 'Только одна форма';
  @override String get mvSource => 'Источник видео';
  @override String get mvSrcAuto => 'Авто (сначала Apple Music, затем YouTube)';
  @override String get mvSrcApple => 'Только Apple Music';
  @override String get mvSrcYt => 'Только YouTube (треки)';
  @override String get mvQualityT => 'Качество видео';
  @override String get mvQAuto => 'Авто';
  @override String get mvQLow => 'Экономия (360p)';
  @override String get mvTypesT => 'Показывать видео для';
  @override String get mvTracks => 'Треки';
  @override String get mvAlbums => 'Альбомы';
  @override String get mvArtists => 'Исполнители';
  @override String get mvModeT => 'Режим';
  @override String get mvModeBest => 'Рекомендуется';
  @override String get mvModeSaver => 'Экономия';
  @override String get mvModeMax => 'Макс. качество';
  @override String get mvModeCustom => 'Свой';
  @override String get mvSrcYtFirst => 'Сначала YouTube, затем Apple Music';

  // ── API tab ──
  @override String get apiTitle => 'API';
  @override String get apiCardSub => 'Используемые сервисы, квоты и расход';
  @override String get apiSumToday => 'Запросов сегодня';
  @override String get apiSumErrors => 'Ошибки';
  @override String get apiSumLimited => 'Ограничено';
  @override String get apiIntro => 'Счётчики относятся только к этому устройству. Провайдеры применяют лимиты по IP-адресу, поэтому другие приложения в той же сети тоже учитываются. Приложение автоматически замедляет или пропускает запросы, чтобы не превышать лимиты.';
  @override String get apiCatListening => 'Данные прослушиваний';
  @override String get apiCatMetadata => 'Метаданные музыки';
  @override String get apiCatArtwork => 'Обложки';
  @override String get apiCatLyrics => 'Тексты песен';
  @override String get apiCatTranslate => 'Перевод';
  @override String get apiCatUpdates => 'Обновления и новости';
  @override String get apiCatOther => 'Загрузка изображений';
  @override String get apiStatusIdle => 'Ещё не использовалось';
  @override String get apiStatusOk => 'OK';
  @override String get apiStatusNear => 'Близко к лимиту';
  @override String get apiStatusPaused => 'Пауза';
  @override String get apiProviderLimit => 'Лимит провайдера';
  @override String get apiNoLimit => 'Не опубликован';
  @override String get apiAppCeiling => 'Потолок приложения';
  @override String apiLimitPer(int n, String win) => '$n запросов / $win';
  @override String get apiWinSecond => 'секунда';
  @override String get apiWinMinute => 'минута';
  @override String get apiWinHour => 'час';
  @override String apiWinSeconds(int s) => '$s сек.';
  @override String get apiWindowUsage => 'Текущее окно';
  @override String get apiRemaining => 'Осталось';
  @override String apiResetsIn(String t) => 'Сброс через $t';
  @override String apiPausedFor(String t) => 'Пауза на $t после ответа о превышении лимита';
  @override String get apiToday => 'Сегодня';
  @override String get apiLastHour => 'За последний час';
  @override String get apiTotal => 'Всего';
  @override String get apiRateLimited => 'Ответы о превышении лимита';
  @override String get apiSkipped => 'Пропущено приложением';
  @override String get apiLastCall => 'Последний вызов';
  @override String get apiNever => 'Никогда';
  @override String get apiNoKey => 'API-ключ не нужен';
  @override String get apiSharedKey => 'Общий публичный тестовый ключ (бесплатный тариф)';
  @override String get apiUnofficial => 'Неофициальная точка доступа: квота не гарантирована, может измениться или быть заблокирована без предупреждения.';
  @override String get apiKeyInUse => 'Используемый ключ';
  @override String get apiOwnKey => 'Ваш собственный ключ Last.fm';
  @override String apiBuiltinKey(int n, int total) => 'Встроенный ключ $n из $total';
  @override String get apiBackupOn => 'Резервный ключ: вкл.';
  @override String get apiBackupOff => 'Резервный ключ: выкл.';
  @override String get apiPerKey => 'Запросов на ключ (сегодня / всего)';
  @override String get apiLastfmNote => 'Last.fm не публикует цифр: при слишком частых запросах с IP он возвращает ошибку 29, а условия запрещают обход. Обычно ориентир — около 5 запросов в секунду на IP; приложение держится ниже 4.';
  @override String get apiStorageTitle => DataSource.lb ? 'Сохранённые данные ListenBrainz' : 'Сохранённые данные Last.fm';
  @override String apiStorageValue(String used, String cap) => '$used из $cap разрешённых';
  @override String get apiStorageOver => DataSource.lb ? 'Превышен лимит 100 МБ из условий API ListenBrainz. Очистите историю скробблов в разделе «Хранилище».' : 'Превышен лимит 100 МБ из условий API Last.fm. Очистите историю скробблов в разделе «Хранилище».';
  @override String get apiReset => 'Сбросить счётчики';
  @override String get apiLimiter => 'Ограничивать запросы';
  @override String get apiLimiterSub => 'Замедляет запросы, чтобы не превышать лимиты API. Выкл. = быстрее, без ожидания.';
  @override String get apiResetBody => 'Все счётчики запросов будут обнулены.';
  @override String get apiResetDone => 'Счётчики сброшены';
}

// ══════════════════════════════════════════════════════════════════════════
//  Keyed strings (ru) — read through tx('key') / tx('key', {'n': '3'}).
//  Placeholders like {n} are replaced by tx(). Keys must exist in all 10
//  strings_xx.dart files (a missing one falls back to English, then French).
// ══════════════════════════════════════════════════════════════════════════
const Map<String, String> kTxRu = {
  'st_notif_on': 'Уведомления включены',
  'st_notif_off': 'Уведомления выключены',
  'st_notif_count': 'Включено типов: {n}',
  'st_notif_perm': 'Нужно разрешение системы',
  'st_notif_none': 'Ни один тип уведомлений не выбран',
  'st_sync_on': 'Автосинхронизация включена',
  'st_sync_off': 'Автосинхронизация выключена',
  'st_sync_on_s': 'Данные обновляются сами.',
  'st_sync_off_s': 'Данные обновляются только по запросу.',
  'st_bkp_on': 'Автоматическое резервное копирование включено',
  'st_bkp_off': 'Автоматическое резервное копирование выключено',
  'st_bkp_on_s': 'Настройки сохраняются автоматически.',
  'st_bkp_off_s': 'Включите, чтобы не потерять настройки.',
  'st_bkp_next': 'Следующее копирование: {d}',
  'cmp_breakdown': 'Что вас объединяет',
  'cmp_by_artists': 'Исполнители',
  'cmp_by_genres': 'Жанры',
  'cmp_by_tracks': 'Треки',
  'cmp_by_albums': 'Альбомы',
  'eco_on': 'Энергосбережение включено',
  'eco_off': 'Энергосбережение выключено',
  'eco_why_manual': 'Всегда включено, по вашему выбору',
  'eco_why_system': 'Режим экономии заряда на устройстве включён',
  'eco_why_battery': 'Заряд батареи: {n}%',
  'eco_off_hint': 'Выберите ниже, когда включать',
  'eco_trig': 'Когда включать',
  'eco_sys_t': 'Когда на устройстве включён режим экономии заряда',
  'eco_sys_s': 'Следует встроенному режиму энергосбережения телефона и выключается вместе с ним.',
  'eco_sys_na': 'Недоступно на этом устройстве (системный режим экономии заряда не обнаружен).',
  'eco_chg': 'Что меняется',
  'eco_chg1': 'Параллакс при наклоне отключается',
  'eco_chg2': 'Частота обновления экрана ограничивается примерно 60 Гц',
  'eco_chg3': 'Фоновые обновления выполняются реже',
  'eco_chg4': 'Анимированные обложки и блеск значков приостанавливаются',
  'eco_chg_note': 'Всё остальное остаётся в полном качестве: изображения, экспорт и карточки для обмена.',
  'lib_section': 'Библиотека',
  'lib_merge_t': 'Объединять версии одного трека',
  'lib_merge_s': 'Ремастеры, синглы, (feat. …) и делюкс-издания считаются одним треком или альбомом, прослушивания суммируются. Ремиксы, концертные и инструментальные версии остаются отдельно.',
  'lib_split_t': 'Разделять коллаборации',
  'lib_split_s': '«Gims & Damso» засчитывается и Gims, и Damso, а не как отдельный артист. Группы вроде «Simon & Garfunkel» остаются целыми.',
  'lib_step_t': 'Ваша библиотека',
  'lib_step_s': 'Выберите, как приложение объединяет ваши прослушивания. Это можно изменить в любой момент в настройках.',
  'bk_dash_t': 'Дашборд и запуск',
  'bk_dash_s': 'Разделы, шапка, карточки статистики, обзор, стартовая вкладка',
  'bk_notif_t': 'Уведомления',
  'bk_notif_s': 'Итоги, вехи, новости и значки',
  'bk_lib_t': 'Настройки библиотеки',
  'bk_lib_s': 'Объединение версий, разделение коллабораций',
  'bk_prof_t': 'Избранные профили',
  'bk_prof_s': 'Профили Last.fm, добавленные в избранное',
  'about_legal_t': 'Правовая информация',
  'about_legal_site_t': 'Правовая информация и конфиденциальность',
  'about_legal_site_s': 'Издатель, обрабатываемые данные, сторонние сервисы, ваши права',
  'about_licenses_t': 'Лицензии открытого кода',
  'about_licenses_s': 'Flutter и все используемые пакеты',
  'about_legal_editor': 'Издано Sano Bld, независимым разработчиком. Свяжитесь с нами в Discord или через issues на GitHub.',
  'about_legal_privacy': 'Ваши данные остаются на устройстве, и мы не храним их копий. Приложение обращается напрямую к перечисленным здесь сервисам, и каждый получает как минимум ваш IP-адрес и запрос (например, имя исполнителя). Камера используется только для сканирования QR-кодов. Приложение не предназначено для детей младше 15 лет без согласия родителей.',
  'about_legal_marks': 'LastStats независимо и не связано с Last.fm, Spotify, YouTube, Apple, Deezer, TheAudioDB, MusicBrainz, Wikipedia и GitHub и не одобрено ими. Названия и логотипы принадлежат их владельцам, как и обложки и метаданные. Тексты Wikipedia распространяются по лицензии CC BY-SA.',
  'about_readme_t': 'README и активность проекта',
  'about_readme_s': 'README, последние коммиты, workflow, версия, загрузки',
  'fold_show': 'Показать ({n})',
  'fold_hide': 'Свернуть',
  'readme_sub': 'Проект и его активность',
  'readme_version': 'Версия',
  'readme_downloads': 'Загрузки',
  'readme_stars': 'Звёзды',
  'readme_license': 'Лицензия',
  'readme_commits': 'Последние коммиты',
  'readme_workflows': 'Последние workflow',
  'readme_retry': 'Повторить',
  'readme_github': 'Открыть на GitHub',
  'readme_failed': 'Не удалось загрузить (нет сети или лимит GitHub).',
  'ago_min': '{n} мин назад',
  'ago_h': '{n} ч назад',
  'ago_d': '{n} дн. назад',
  'load_restored': 'Восстановлено скробблов: {n}',
  'load_ready': 'Готово к импорту',
  'load_connecting': 'Подключение к Last.fm…',
  'load_done': 'Импорт завершён',
  'txt_sec': 'Текст',
  'txt_size': 'Размер текста',
  'txt_font': 'Шрифт',
  'txt_font_def': 'По умолчанию (Android)',
  'font_import': 'Импортировать шрифт',
  'font_import_s': 'Файл .ttf или .otf (до 3 МБ)',
  'font_remove': 'Удалить импортированный шрифт',
  'font_bad': 'Этот шрифт нельзя использовать: файл повреждён или больше 3 МБ',
  'qs_l8_t': 'Шрифт',
  'art_popular': 'Популярные',
  'art_recent': 'Новые',
  'bio_src_wiki': 'Источник: Википедия',
  'bio_src_wiki_orig': 'Оригинальный текст · Википедия',
  'dash_motion_t': 'Анимированная обложка на главной',
  'dash_motion_s': 'Воспроизводит видео текущего трека на карточке воспроизведения и в шапке. Требуются видеообложки.',
  'onb_cov_t': 'Обложки, изображения и анимации',
  'onb_cov_s': 'Выберите форму изображений, способ отображения обложек и стиль анимаций.',
  'onb_sync_t': 'Синхронизация и батарея',
  'onb_sync_s': 'Поддерживайте статистику в актуальном состоянии, не расходуя слишком много заряда телефона.',
  'onb_autosync_t': 'Автоматическая синхронизация',
  'onb_autosync_s': 'Приложение регулярно проверяет в фоновом режиме, появились ли у вас новые прослушивания.',
  'onb_freq': 'Частота проверки',
  'onb_every_h': 'Интервал в часах: {h}',
  'onb_every_1h': 'Каждый час',
  'load_backup_note': 'Найдена резервная копия: проверяются только новые скробблы.',
  'dash_nowplay': 'Сейчас играет',
  'dash_stats': 'Статистика',
  'dash_recent': 'Недавние прослушивания',
  'dash_discover': 'Обзор',
  'dash_friends': 'Друзья',
  'dash_chart': 'График дашборда',
  'dash_calendar': 'Календарь',
  'dash_monthly': 'По месяцам',
  'cache_video_t': 'Анимированные обложки в памяти',
  'cache_video_s': 'Видеопамять: {mem} · активных плееров: {players} · ссылок в кэше: {links}',
  'cache_video_short': 'Анимации',
  'cache_video_cleared': 'Видео анимированных обложек удалены из памяти',
  'cache_memory_section': 'Память',
  'cache_storage_section': 'Хранилище',
  'lvl': 'Уровень {n}',
  'lvl_history': 'История уровней',
  'set_mblur_t': "Размытие при движении",
  'menu_copied': "Скопировано",
  'menu_select': "Выбрать",
  'sel_count': "Выбрано: {n}",
  'sel_remove': "Убрать из избранного",
  'sel_cancel': "Отмена",
  'menu_add_folder': "Добавить в папку",
  'menu_copy_title': "Копировать название",
  'menu_copy_both': "Копировать исполнителя – название",
  'set_mblur_s': "Лёгкое размытие при переходах между страницами и появлении элементов",
  'ui_widget_bg': "Фон виджета",
  'ui_widget_bg_d': "Постер использует формы темы; Однотонный — чёрный или белый в зависимости от светлой/тёмной темы; Нет — прозрачный",
  'ui_widget_bg_poster': "Постер",
  'ui_widget_bg_plain': "Однотонный",
  'ui_widget_bg_none': "Нет",
  'about_insp_podium': "Вдохновение: мягкое размытие при переходах появления / исчезновения",
  'about_insp_metrolist': "Вдохновение: скольжение + затухание между вкладками (Material 3)",
  'about_insp_m3skill': "Принципы движения: кривые, пружины, общая ось",
  'ui_beta': "Бета",
  'ui_nothing_red_sub': "Красный #FF2020",
  'ui_nothing_yellow_sub': "+ Жёлтый #FFC700",
  'set_living_t': 'Живые обложки',
  'set_living_s': 'Изображения плавно двигаются с лёгким эффектом приближения и глубины.',
  'set_motion_t': 'Видеообложки',
  'set_motion_s': 'Воспроизводит анимированную видеообложку, если она есть у трека.',
  'set_achv_t': 'Достижения и уровни',
  'set_achv_s': 'Следите за своими целями, значками и уровнем аккаунта.',
  'cache_img_limit_t': 'Лимит кэша фото',
  'cache_img_limit_s': 'Обложки, фото артистов и аватары. Сначала удаляются самые старые.',
  'cache_vid_limit_t': 'Лимит кэша видео',
  'cache_vid_limit_s': 'Анимированные обложки, сохранённые на устройстве для просмотра офлайн (Android).',
  'cache_video_off': 'Выкл.',
  'cache_vid_disk_t': 'Анимированные обложки на диске',
  'cache_vid_disk_s': '{size} · Сохранённые анимированные обложки',
  'ap_harmony_title': 'Стиль цвета',
  'ap_harmony_mono': 'Монохром',
  'ap_harmony_mono_sub': 'Один оттенок разной интенсивности. Нейтральные поверхности остаются сдержанными',
  'ap_harmony_tinted': 'С оттенком',
  'ap_harmony_tinted_sub': 'Один оттенок, и даже нейтральные цвета (фон, рамки, текст) получают лёгкий оттенок. Никакого серого',
  'ap_harmony_classic': 'Классика',
  'ap_harmony_classic_sub': 'Стандартный Material You с несколькими дополнительными оттенками',
  'ap_harmony_vivid': 'Яркий',
  'ap_harmony_vivid_sub': 'Один оттенок, более насыщенный и интенсивный',
  'ap_harmony_soft': 'Мягкий',
  'ap_harmony_soft_sub': 'Один оттенок, более приглушённый, ближе к серому',
  'gr_night1': 'Ещё не спишь, {name}?',
  'gr_night2': 'Ночь с музыкой, {name}',
  'gr_night3': 'С музыкой ночи звучат лучше, {name}',
  'gr_morning1': 'Доброе утро, {name}',
  'gr_morning2': 'Как спалось, {name}?',
  'gr_morning3': 'Отличное начало дня, {name}',
  'gr_afternoon1': 'Добрый день, {name}',
  'gr_afternoon2': 'Рады снова видеть, {name}',
  'gr_afternoon3': 'Вы вернулись, {name}',
  'gr_evening1': 'Добрый вечер, {name}',
  'gr_evening2': 'Приятного вечера, {name}',
  'gr_evening3': 'Вы вернулись, {name}',
  'gr_weekend1': 'Хороших выходных, {name}',
  'gr_weekend2': 'Наслаждайтесь выходными, {name}',
  'gr_playing1': 'Музыка в разгаре, {name}',
  'gr_playing2': 'Отличный выбор, {name}',
  'gr_playing3': 'Звучит отлично, {name}',
  'gr_heavy1': 'Всё такой же меломан, {name}',
  'gr_heavy2': 'Скробблы не заканчиваются, {name}',
  'gr_birthday1': 'С годовщиной аккаунта, {name}!',
  'gr_birthday2': 'Уже {years} г. вместе, {name}!',
  'gr_catchup1': '{friend} догоняет вас, {name}!',
  'gr_catchup2': 'Осторожно, {friend} уже дышит в спину, {name}',
  'gr_christmas1': 'С Рождеством, {name}!',
  'gr_christmas2': 'Счастливых праздников, {name}',
  'gr_newyear1': 'С Новым годом, {name}!',
  'gr_newyear2': 'Год, полный музыки, {name}!',
  'gr_easter1': 'Христос воскресе, {name}!',
  'gr_easter2': 'Светлой Пасхи, {name}',
  'gr_spring1': 'Пришла весна, {name}',
  'gr_spring2': 'Весенний плейлист, {name}?',
  'gr_summer1': 'Летнее настроение, {name}',
  'gr_summer2': 'Наслаждайтесь солнцем, {name}',
  'gr_autumn1': 'Осеннее настроение, {name}',
  'gr_autumn2': 'Листья падают, музыка остаётся, {name}',
  'gr_winter1': 'Зима с музыкой, {name}',
  'gr_winter2': 'Согрейтесь музыкой, {name}',
  'hdr_pick_t': 'Выбрать изображение на устройстве',
  'hdr_pick_s': 'Хранится в приложении и заменяет ссылку',
  'hdr_pick_set': 'Используется изображение с устройства (вместо ссылки)',
  'hdr_remove_t': 'Удалить изображение с устройства',
  'hdr_too_big': 'Изображение слишком большое (максимум 4 МБ)',
  'hdr_invalid': 'Недопустимое изображение',
  'cache_confirm_t': 'Очистить этот кэш?',
  'cache_confirm_b': '«{name}» будет удалён. Это действие нельзя отменить.',
  'cache_api_limit_t': 'Лимит данных API',
  'cache_api_limit_s': 'Максимальный размер сохранённых данных API. Сначала удаляются самые старые.',
  'key_internal_use': 'Использовать встроенный ключ приложения',
  'key_internal_help': 'Резервный вариант: этот ключ общий для пользователей. Он может исчерпать лимиты или перестать работать, и часть функций тогда не заработает. По возможности используйте свой ключ.',
  'key_internal_active': 'Встроенный ключ приложения',
  'key_fallback_title': 'Встроенный ключ как резерв',
  'key_fallback_sub': 'Сначала используется ваш ключ. Если Last.fm его отклонит, приложение автоматически повторит запрос со встроенным ключом.',
  'key_use_own': 'Использовать мой собственный API-ключ',
  'key_change_title': 'Сменить API-ключ',
  'key_change_sub': 'Замените свой ключ другим или перейдите на встроенный ключ приложения.',
  'key_change_sub_internal': 'Сейчас используется общий ключ приложения. Добавьте свой ключ, чтобы не зависеть от лимитов других пользователей.',
  'key_change_intro': 'Введите новый API-ключ для этого аккаунта или вернитесь к встроенному ключу приложения. Ваше имя пользователя и статистика не изменятся.',
  'key_change_intro_internal': 'Этот аккаунт сейчас использует встроенный ключ приложения. Вставьте ниже свой API-ключ Last.fm, чтобы заменить его. Ваше имя пользователя и статистика не изменятся.',
  'key_change_hint': 'API-ключ состоит из 32 символов. Создать его или найти свой можно на last.fm/api/accounts.',
  'key_change_invalid_len': 'API-ключ должен состоять ровно из 32 символов. Убедитесь, что вы скопировали его целиком.',
  'key_change_same': 'Этот аккаунт уже использует этот ключ. Введите другой.',
  'key_change_check_failed': 'Last.fm не принял этот ключ. Проверьте, что он указан верно и что есть подключение к интернету, и повторите попытку.',
  'key_change_favorites_warn': 'Подключение к избранному будет отключено, так как оно привязано к старому ключу. Позже вы сможете подключить его снова с помощью своего секретного ключа.',
  'key_change_apply': 'Применить',
  'key_change_success': 'API-ключ обновлён.',
  'key_internal_fav_note': 'Для избранного нужны ваш собственный API-ключ и секретный ключ Last.fm. Добавьте свой ключ выше, чтобы включить избранное.',
  'faq_q15': 'Можно ли сменить API-ключ после входа?',
  'faq_a15': 'Да. Откройте Настройки > Аккаунт и нажмите «Сменить API-ключ». Вы можете заменить свой ключ другим или добавить собственный, если вначале выбрали встроенный ключ. Статистика останется прежней, нужно будет только заново подключить избранное.',
  'nothing_wip_badge': 'Дорабатывается',
  'nothing_wip_msg': 'Стиль Nothing OS сейчас дорабатывается, поэтому пока недоступен. Его можно будет включить в одной из следующих версий.',
  'ui_play_preview': 'Воспроизвести фрагмент',
  'ntf_test_title': '🔔 Тестовое уведомление',
  'ntf_test_body': 'Уведомления LastStats работают!',
  'ui_not_enough_data_yet_sy': 'Пока недостаточно данных — синхронизируйте всю историю в настройках.',
  'ui_level': 'Уровень {level}',
  'ui_fetching': 'Загрузка {currentYea}… ({yearIndex}/{totalYears})',
  'ui_which_chart': 'Какой график?',
  'ui_which_period': 'Какой период?',
  'ui_all_time': 'За всё время',
  'ui_exporting': 'Экспорт…',
  'ui_chart_not_available_fo': 'Этот график недоступен для выбранного периода',
  'ui_could_not_generate_the': 'Не удалось создать изображение. Повторите попытку.',
  'ui_error': 'Что-то пошло не так',
  'ui_loading_history': 'Загрузка истории{yearLabel}… {pct}%',
  'ui_charts_will_be_more_ac': 'После загрузки графики станут точнее.',
  'ui_load_the_full_history_': 'Загрузите полную историю, чтобы увидеть все годы.',
  'ui_load': 'Загрузить',
  'ui_based_on_scrobbles_all': 'На основе {v_hourlyCou} скробблов (все годы)',
  'ui_all_available_years': 'Все доступные годы',
  'ui_based_on_scrobbles_fro': 'На основе {v_hourlyCou} скробблов за {v_selectedY}',
  'ui_based_on_recent_scrobb': 'На основе {v_hourlyCou} последних скробблов',
  'ui_analysing_your_last_20': 'Анализ последних ~200 скробблов',
  'ui_all_time_loading': 'За всё время (данные {v_selectedY} загружаются)',
  'ui_all_time_2': 'За всё время',
  'ui_export_a_chart': 'Экспорт графика',
  'ui_scrobble_progression': 'Динамика скробблов',
  'ui_your_musical_genres': 'Ваши музыкальные жанры',
  'ui_based_on_your_top_arti': 'На основе ваших топ-артистов (за всё время)',
  'ui_listening_habits': 'Привычки прослушивания',
  'ui_album_distribution': 'Распределение по альбомам',
  'ui_listening_calendar': 'Музыкальный календарь',
  'ui_daily_activity_to': 'Активность по дням — {first} – {last}',
  'ui_daily_activity_all_yea': 'Активность по дням — все годы',
  'ui_daily_activity': 'Активность по дням — {v_selectedY}',
  'ui_load_history_to_see': 'Загрузите историю, чтобы увидеть {v_selectedY}',
  'ui_daily_activity_last_12': 'Активность по дням — последние 12 месяцев',
  'ui_all_years': 'все годы',
  'ui_listening_streaks': 'Серии прослушиваний',
  'ui_total': 'Всего',
  'ui_avg_mo': 'В среднем/мес.',
  'ui_best_month': 'Лучший месяц',
  'ui_hourly_distribution': 'Распределение по часам',
  'ui_activity_by_day_of_wee': 'Активность по дням недели',
  'ui_current_streak': 'Текущая серия',
  'ui_d': 'д',
  'ui_best_streak': 'Лучшая серия',
  'ui_best_streak_started_on': 'Лучшая серия началась {bestStart}',
  'ui_no_data_for_this_perio': 'Нет данных за этот период',
  'ui_load_history_to_displa': 'Загрузите историю, чтобы показать {what}',
  'ui_less': 'Меньше',
  'ui_more': 'Больше',
  'ui_scan_a_profile': 'Сканировать профиль',
  'ui_lvl': 'Ур. {level}',
  'ui_qr_code': 'QR-код?',
  'ui_add_a_qr_code_to_the_s': 'Добавить QR-код на отправляемое изображение, чтобы любой мог отсканировать ваш профиль?',
  'ui_no_qr': 'Без QR',
  'ui_to_the_app': 'В приложение',
  'ui_to_last_fm': 'На Last.fm',
  'ui_compare_music_taste': 'Сравнить музыкальные вкусы',
  'ui_syncing_full_library': 'Синхронизация данных…',
  'ui_see_more': 'Показать ещё',
  'ui_no_achievements_unlock': 'Достижений пока нет. Продолжайте слушать, чтобы получить первое!',
  'ui_no_animated_cover_for_': 'У этого альбома нет анимированной обложки',
  'ui_source': 'Источник: {source}',
  'ui_view_on_last_fm': 'Смотреть на Last.fm',
  'ui_original_text_last_fm_': 'Исходный текст: Last.fm — Перевод: Google Translate',
  'ui_source_last_fm': 'Источник: Last.fm',
  'ui_dark': 'Тёмная',
  'ui_light': 'Светлая',
  'ui_system': 'Системная',
  'ui_colored_widgets': 'Цветные виджеты',
  'ui_tint_home_screen_widge': 'Окрашивает виджеты акцентным цветом',
  'ui_search_settings': 'Поиск настройки…',
  'ui_no_settings_found': 'Нет настроек, подходящих под ваш запрос',
  'ui_all': 'Все',
  'ui_battery_saver': 'Экономия заряда',
  'ui_save_battery_fewer_eff': 'Экономия заряда, меньше эффектов',
  'ui_musical_soulmates': 'Музыкальные родственные души',
  'ui_great_compatibility': 'Отличная совместимость',
  'ui_some_common_ground': 'Есть кое-что общее',
  'ui_fairly_different_taste': 'Вкусы довольно разные',
  'ui_worlds_apart_musically': 'Противоположные музыкальные миры',
  'ui_this_is_your_own_profi': 'Это ваш собственный профиль!',
  'ui_artists_from_your_hist': '{uniqueArti} артистов из вашей истории · вся библиотека {targetUser}',
  'ui_artists_from_your_hist_2': '{uniqueArti} артистов из вашей истории · топ-200 {targetUser}',
  'ui_full_library_api': 'Вся библиотека (API)',
  'ui_top_200_artists_tracks': 'Топ-200 артистов и треков (API)',
  'ui_could_not_work_out_the': 'Не удалось рассчитать совместимость.',
  'ui_music_compatibility': 'Музыкальная совместимость',
  'ui_analyzing_musical_tast': 'Анализ музыкальных вкусов…',
  'ui_artist': 'Артистов: {v_totalArti}',
  'ui_track': 'Треков: {v_totalTrac}',
  'ui_album': 'Альбомов: {v_totalAlbu}',
  'ui_shared_tracks': 'Общие треки',
  'ui_shared_artists': 'Общие артисты',
  'ui_no_shared_artists_foun': 'Общих артистов не найдено.',
  'ui_shared_albums': 'Общие альбомы',
  'ui_play_count_unavailable': 'Число прослушиваний недоступно для одного из вас.',
  'ui_you_listen_to_this_x_m': 'Вы слушаете это в {x} раз чаще, чем {theirUsern}.',
  'ui_listens_to_this_x_more': '{theirUsern} слушает это в {x} раз чаще, чем вы.',
  'ui_you_both_listen_to_thi': 'Вы слушаете это примерно одинаково.',
  'ui_plays': '{plays} прослушиваний',
  'ui_compatibility': 'совместимость',
  'ui_you_both_love': 'ВЫ ОБА ЛЮБИТЕ',
  'ui_shared_top_artist': 'ОБЩИЙ ЛЮБИМЫЙ АРТИСТ',
  'ui_achievements': 'Достижения',
  'ui_qr_not_recognized_not_': 'QR-код не распознан — это не профиль LastStats/Last.fm',
  'ui_scan_a_profile_s_qr_co': 'Отсканируйте QR-код профиля',
  'ui_favorites': 'Избранное',
  'ui_advanced_youtube_music': 'Продвинутый клиент YouTube Music.',
  'ui_syncs_the_glyphs_of_no': 'Синхронизирует Glyph телефонов Nothing с музыкой.',
  'ui_sources': 'Источники',
  'ui_official_flutter_docs_': 'Официальная документация Flutter.',
  'ui_official_material_3_gu': 'Официальное руководство Material 3 для Flutter.',
  'ui_flutter_api_reference_': 'Справочник API Flutter для темы Material 3.',
  'ui_official_flutter_packa': 'Официальный пакет Flutter для адаптивных макетов.',
  'ui_android_widgets': 'Виджеты Android',
  'ui_applies_the_accent_col': 'Применяет акцентный цвет к фону виджетов на главном экране. Выкл: чисто белый или чёрный.',
  'ui_turns_off_tilt_paralla': 'Отключает параллакс при наклоне, ограничивает частоту обновления экрана и замедляет фоновые обновления — всё остальное остаётся в полном качестве (изображения, экспорт, карточки для обмена).',
  'ui_always_on': 'Всегда включено',
  'ui_force_eco_mode_on_rega': 'Принудительно включает режим экономии при любом уровне заряда.',
  'ui_auto_activate': 'Автовключение',
  'ui_turn_on_below_a_batter': 'Включать режим экономии энергии при низком заряде батареи',
  'ui_switches_on_by_itself_': 'Режим экономии энергии включается сам, когда заряд батареи становится низким. Точный уровень можно выбрать позже в настройках.',
  'ui_threshold': 'Порог',
  'ui_choose_the_tab_display': 'Выберите вкладку, которая открывается при запуске приложения.',
  'ui_the_selected_tab_will_': 'Выбранная вкладка появится при следующем запуске приложения.',
  'ui_friends_sync': 'Синхронизация друзей',
  'ui_sync_frequency': 'Частота синхронизации',
  'ui_daily': 'Каждый день',
  'ui_resync_everyone': 'Синхронизировать всех заново',
  'ui_version_history': 'История версий',
  'ui_could_not_load_release': 'Не удалось загрузить историю версий. Проверьте подключение и повторите попытку.',
  'ui_installed_dev_build_un': 'Установлена: dev-сборка (версия неизвестна)',
  'ui_installed': 'Установлена: {displayVer}',
  'ui_search_a_version_or_ch': 'Поиск версии или списка изменений…',
  'ui_official': 'Официальные',
  'ui_no_release_matches_you': 'Нет версий, соответствующих поиску.',
  'ui_latest': 'ПОСЛЕДНЯЯ',
  'ui_installed_2': 'УСТАНОВЛЕНА',
  'ui_no_description': 'Для этой версии нет описания.',
  'ui_download': 'Скачать',
  'ui_view_release': 'Открыть релиз',
  'ui_details': 'Подробнее',
  'ui_all_past_releases_chan': 'Все прошлые версии, списки изменений и загрузки',
  'ui_please_fill_both_field': 'Заполните оба поля, чтобы продолжить.',
  'svc_title': 'Выберите сервис',
  'svc_sub': 'LastStats читает Ваши прослушивания из одного из этих двух сервисов.',
  'svc_lfm_s': 'Ваша история Last.fm.',
  'svc_lfm_paid': 'Бесплатно',
  'svc_lb_s': 'Бесплатно и с открытым исходным кодом (MetaBrainz). Простой вход с помощью Вашего пользовательского токена.',
  'svc_free': 'Бесплатно',
  'svc_back': 'Сменить сервис',
  'lb_title': 'Вход в ListenBrainz',
  'lb_steps': '1. Создайте бесплатный аккаунт ListenBrainz или войдите. 2. Откройте настройки ListenBrainz. 3. Скопируйте Ваш пользовательский токен и вставьте его сюда.',
  'lb_token': 'Пользовательский токен',
  'lb_create': 'Создать аккаунт ListenBrainz',
  'lb_get_token': 'Получить токен',
  'lb_docs': 'Справка по API',
  'lb_connect': 'Подключить',
  'lb_invalid': 'Неверный токен. Проверьте его в настройках ListenBrainz.',
  'lb_neterr': 'Не удалось связаться с ListenBrainz. Проверьте подключение к интернету.',
  'lb_ok': 'ListenBrainz подключён ({name}).',
  'lb_empty': 'Вставьте Ваш токен, чтобы продолжить.',
  'sw_title': 'Найдены локальные данные',
  'sw_body': 'В приложении уже сохранено {n} прослушиваний. Что сделать при переходе на новый сервис?',
  'sw_transfer': 'Перенести',
  'sw_transfer_s': 'Отправляет эти прослушивания в ListenBrainz и оставляет их в приложении.',
  'sw_merge': 'Объединить',
  'sw_merge_s': 'Сохраняет старые данные и добавляет данные нового сервиса. При конфликте приоритет у Last.fm.',
  'sw_fresh': 'Начать заново',
  'sw_fresh_s': 'Удаляет локальные данные и загружает заново из нового сервиса.',
  'sw_ok': 'OK',
  'sw_sending': 'Отправка прослушиваний… {done} / {total}',
  'sw_merging': 'Объединение… {year}',
  'sw_fail': 'Перенос не удался. Ваши локальные данные сохранены.',
  'lfm_create': 'Создать аккаунт Last.fm',
  'conn_lb_desc': 'Ваши прослушивания читаются из ListenBrainz с помощью Вашего токена. Запросы в Last.fm не отправляются.',
  'acct_lb_token': 'Токен ListenBrainz',
  'acct_lb_info': 'Токен находится в настройках ListenBrainz. Держите его в секрете: он даёт доступ к Вашему аккаунту.',
  'acct_lb_profile': 'Профиль ListenBrainz',
  'acct_lb_view': 'Открыть в ListenBrainz',
  'acct_switch': 'Сменить сервис',
  'acct_switch_s': 'Переключиться с Last.fm на ListenBrainz или обратно',
  'ui_api_key_must_be_32_cha': 'Ключ API должен состоять ровно из 32 символов.',
  'ui_profile_not_found': 'Профиль не найден. Проверьте имя пользователя и повторите попытку.',
  'ui_chart_monthly': 'Столбцы по месяцам',
  'ui_chart_cumul': 'Динамика',
  'ui_chart_genres': 'Музыкальные жанры',
  'ui_chart_habits': 'Привычки прослушивания',
  'ui_chart_artists': 'Распределение артистов',
  'ui_chart_albums': 'Распределение альбомов',
  'ui_chart_calendar': 'Календарь прослушиваний',
  'ui_chart_streaks': 'Серии прослушиваний',
  'ui_band_night': 'Ночь',
  'ui_band_morning': 'Утро',
  'ui_band_afternoon': 'День',
  'ui_band_evening': 'Вечер',
  'qs_t1_t': 'Режим OLED',
  'qs_t1_s': 'Чисто чёрный фон, экономит заряд на OLED-экранах',
  'qs_t2_t': 'Режим энергосбережения',
  'qs_t2_s': 'Меньше анимаций и фоновых обновлений для экономии заряда',
  'qs_t3_t': 'Уведомления о новостях',
  'qs_t3_s': 'Оповещения о новых функциях, исправлениях и объявлениях',
  'qs_t4_t': 'Тактильная отдача',
  'qs_t4_s': 'Короткая вибрация при нажатиях, выборе и смахивании',
  'qs_t5_t': 'Достижения',
  'qs_t5_s': 'Показывает полученные достижения и ваш уровень',
  'qs_l1_t': 'Акцентный цвет',
  'qs_l2_t': 'Тема',
  'qs_l3_t': 'Язык',
  'qs_l4_t': 'Музыкальная платформа',
  'qs_l5_t': 'Аккаунт',
  'qs_l6_t': 'Синхронизация',
  'qs_l7_t': 'Кэш',
  'img_src_lastfm': 'Источник: Last.fm',
  'img_src_ytmusic': 'Источник: YouTube Music',
  'img_src_itunes': 'Источник: Apple Music',
  'img_src_deezer': 'Источник: Deezer',
  'img_src_audiodb': 'Источник: TheAudioDB',
  'img_src_musicbrainz': 'Источник: MusicBrainz',
  'img_src_wikipedia': 'Источник: Википедия',
  'ds_type_artist': 'Исполнитель',
  'ds_type_album': 'Альбом',
  'ds_type_track': 'Трек',
  'pf_1': '👤 Профиль пользователя',
  'pf_2': '🎤 Топ исполнителей — всё время',
  'pf_3': '💿 Топ альбомов — всё время',
  'pf_4': '🎵 Топ треков — всё время',
  'pf_5': '⏱️ Недавние прослушивания',
  'pf_6': '🗓️ Эта неделя',
  'pf_7': '📅 Этот месяц',
  'pf_8': '📅 Последние 3 месяца',
  'pf_9': '📅 Последние 6 месяцев',
  'pf_10': '📅 Последние 12 месяцев',
  'pf_11': '📊 История по месяцам',
  'pf_12': '❤️ Любимые треки',
  'pf_13': '🗓️ Топ исполнителей — неделя',
  'pf_14': '🗓️ Альбомы и треки — неделя',
  'ds_tier_next': '{n} / {next} до следующего уровня',
  'ds_tier_max': 'Максимальный уровень достигнут 🎉',
  'ds_tier_first': 'Слушайте этот трек, чтобы открыть первый уровень (от {n} прослушиваний).',
  'sl_import': 'Импорт ваших данных',
  'sl_done': 'Импортировано!',
  'sl_connect': 'Подключение к Last.fm…',
  'sec_chart': 'График / календарь',
  'stat_avg_day': 'В среднем / день',
  'stat_avg_week': 'В среднем / неделя',
  'stat_days_active': 'Активные дни',
  'stat_scrobbles_week': 'Скробблы (неделя)',
  'accent_purple': 'Фиолетовый',
  'accent_blue': 'Синий',
  'accent_green': 'Зелёный',
  'accent_red': 'Красный',
  'accent_orange': 'Оранжевый',
  'accent_pink': 'Розовый',
  'accent_teal': 'Бирюзовый',
  'accent_neutral': 'Нейтральный',
  'shape_title': 'Форма изображений',
  'shape_covers': 'Обложки, исполнители и альбомы',
  'shape_mix': 'Микс',
  'shape_square': 'Квадрат',
  'shape_circle': 'Круг',
  'shape_pick_one': 'Или выберите одну форму',
  'friend_listening': 'Слушает',
  'friend_offline': 'Не в сети',
  'tier_none': 'Нет уровня',
  'src_title': 'Источники',
  'src_scrobbles_meta': 'Скробблы и метаданные',
  'src_artwork': 'Обложка',
  'src_audio_preview': 'Аудиоотрывок',
  'src_video_artwork': 'Видеообложка',
  'tip_love': 'Добавить в избранное',
  'rail_expand': 'Развернуть боковую панель',
  'rail_collapse': 'Свернуть боковую панель',
  'a11y_loading': 'Загрузка',
  'bk_pick_folder': 'Выберите папку автоматической копии',
  'bk_save_title': 'Сохранить резервную копию LastStats',
  'bk_pick_file': 'Выберите файл резервной копии LastStats',
  'nch_milestone_d': 'Уведомляет, когда вы достигаете вехи скробблов',
  'nch_grand_d': 'Особые уведомления о крупных вехах (1K, 10K, 100K, 1M…)',
  'nch_recap_d': 'Ежедневные и еженедельные итоги прослушивания',
  'nch_update_d': 'Уведомляет о выходе новой версии LastStats',
  'nch_news_d': 'Новые функции, исправления и объявления о LastStats',
  'nch_sync_d': 'Ход синхронизации всей истории скробблов',
  'ntf_grand_1000000': 'Миллион скробблов. Это легендарно. 🎸',
  'ntf_grand_500000': 'Полмиллиона скробблов. Вы не останавливаетесь. 🎧',
  'ntf_grand_250000': '{n} скробблов — музыка не кончается. 🎶',
  'ntf_grand_100000': '{n} скробблов! Вы настоящий меломан. 🔥',
  'ntf_grand_50000': '{n} скробблов. Действительно впечатляет. 🎵',
  'ntf_grand_25000': '{n} скробблов, и вы всё ещё в ударе!',
  'ntf_grand_10000': '{n} скробблов — вы достигли пятизначного числа! 🎉',
  'ntf_grand_5000': '{n} скробблов, и счёт продолжается!',
  'ntf_grand_1000': 'Ваши первые {n} скробблов. Путешествие начинается. 🎵',
  'ntf_update_title': 'LastStats {v} доступна',
  'ntf_update_body': 'Новая версия готова к загрузке.',
  'ntf_milestone_title': '🎵 Веха: {n} скробблов',
  'ntf_milestone_body': 'Вы только что достигли {n} скробблов на Last.fm 🎶',
  'ntf_daily_title': '📊 Итоги дня · {d}',
  'ntf_weekly_title': '📅 Итоги недели · {w}',
  'ntf_year_title': '👀 Ваш итог {y} года готов',
  'ntf_year_body': 'Узнайте, как прошёл ваш {y} год в музыке: исполнители, треки, альбомы и многое другое.',
  'ntf_recap_body': '{n} скробблов · Топ: {a}',
  'ntf_n_today': '{n} скробблов сегодня',
  'ntf_n_week': '{n} скробблов за неделю',
  'ntf_top_artist': 'Топ-исполнитель: {a}',
  'ntf_update_avail': '🆕 Доступно обновление',
  'ntf_update_ready': 'LastStats {v} готова — нажмите, чтобы посмотреть.',
  'ntf_sync_title': '🔄 Синхронизация скробблов…',
  'ntf_sync_done': '✅ Скробблы синхронизированы',
  'ntf_sync_new': 'Добавлено новых скробблов: {n}.',
  'ntf_grand_t': '{v} скробблов!',
  'ntf_year': '{y} год',
  'ntf_week': 'Неделя {w}',
  'reorder': 'Изменить порядок',
  'sp_login_t': 'Вход в Spotify',
  'sp_login_hint': 'Войдите, указав свою почту и пароль Spotify. Окно закроется само после входа.',
  'sp_risk_note': 'Внимание: эта функция использует неофициальные запросы Spotify, а не официальный API. Spotify может изменить или заблокировать её в любой момент, она может перестать работать, а её использование может нарушать условия использования Spotify, что может привести к ограничениям вашего аккаунта Spotify. Используйте на свой риск.',
  'sp_perf_note': 'Производительность: для поиска Canvas в фоне запускается скрытый веб-плеер и выполняются дополнительные сетевые запросы. Это может увеличить расход батареи, трафика и памяти и немного замедлить приложение. Если заметите это, уберите Spotify из этого списка.',
  'sp_t': 'Spotify (Canvas)',
  'sp_on': 'Подключено',
  'sp_off': 'Не подключено',
  'sp_off_s': 'Вы вышли из Spotify. Войдите снова, чтобы получать анимированные обложки Canvas.',
  'mv_ytdash_t': 'Также на главной',
  'mv_ytdash_s': 'Использовать YouTube для анимированной обложки на фоне профиля на главной (по умолчанию выключено)',
  'yr_title': 'Итоги года',
  'yr_loading': 'Ваш итог уже в пути, не переключайтесь…',
  'yr_error': 'Ой, не удалось загрузить скробблы. Проверьте подключение.',
  'yr_retry': 'Повторить',
  'yr_empty': 'В {year} году скробблов нет… творческий отпуск?',
  'yr_intro_h': 'Ваш {year} год в музыке',
  'yr_scrobbles': 'скробблов',
  'yr_total_intro': 'В этом году вы прослушали целых:',
  'yr_hours': 'Это примерно {h} часов музыки. Ваши уши заслужили медаль! (оценка)',
  'yr_top_artist': 'Ваш исполнитель-любимчик',
  'yr_top_artists': 'Топ исполнителей',
  'yr_top_tracks': 'Топ треков',
  'yr_top_albums': 'Топ альбомов',
  'yr_plays': '{n} прослушиваний',
  'yr_months_h': 'Ваш год по месяцам',
  'yr_months': 'Янв,Фев,Мар,Апр,Май,Июн,Июл,Авг,Сен,Окт,Ноя,Дек',
  'yr_best_month': 'Самый активный месяц — {m}, {n} скробблов. Было жарко!',
  'yr_best_day': 'Самый насыщенный день — {d}, {n} скробблов. Наушники дымились!',
  'yr_when_h': 'Когда вы слушаете',
  'yr_p_night': 'Вы слушаете в основном ночью: настоящая сова',
  'yr_p_morning': 'Вы слушаете в основном утром: кофе и плейлист — идеальный дуэт',
  'yr_p_day': 'Вы слушаете в основном днём: саундтрек ваших будней',
  'yr_p_evening': 'Вы слушаете в основном вечером: атмосфера — ваше всё',
  'yr_peak': 'Пик прослушивания приходится на {h}:00, а любимый день недели — {d}.',
  'yr_streak_h': 'Ваша регулярность, как у метронома',
  'yr_streak': 'дней',
  'yr_style': 'Настроить',
  'yr_flame_h': 'Песня вашей серии',
  'yr_flame_s': 'прослушиваний за вашу серию из {n} дней',
  'yr_day_h': 'Ваш рекорд по одной песне',
  'yr_day_s': 'за один день, {d}. Вот это страсть!',
  'yr_active': 'Вы слушали музыку {n} дней из {t}. А в остальные? Подозрительная тишина…',
  'yr_disc_h': 'Открытия',
  'yr_new': 'исполнителей открыто в этом году. Любопытство налицо!',
  'yr_unique': 'Всего вы послушали {a} разных исполнителей и {t} разных треков. Какое разнообразие!',
  'yr_card_hours': 'часов (оценка)',
  'yr_card_streak': 'дней подряд',
  'yr_friends_h': 'Вы и ваши друзья',
  'yr_rank': 'Вы на {r}-м месте из {n}',
  'yr_you': 'Вы',
  'yr_twin_h': 'Ваш музыкальный близнец',
  'yr_twin_s': 'У вас {n} общих любимых исполнителей. Великие умы мыслят одинаково!',
  'yr_top_track': 'Ваш хит №1',
  'yr_top_album': 'Ваш любимый альбом',
  'yr_line_h': 'Ваш год нарастающим итогом',
  'yr_cal_h': 'Ваш год в календаре',
  'yr_share_h': 'На что уходят прослушивания',
  'yr_share_err': 'Ой, не удалось создать изображение. Попробуйте ещё раз.',
  'yr_share_profile': 'Использовать фото профиля как фон',
  'yr_months_full': 'январь,февраль,март,апрель,май,июнь,июль,август,сентябрь,октябрь,ноябрь,декабрь',
  'yr_months_gen': 'января,февраля,марта,апреля,мая,июня,июля,августа,сентября,октября,ноября,декабря',
  'yr_day_fmt': '{d} {m}',
  'yr_weekdays_full': 'понедельник,вторник,среда,четверг,пятница,суббота,воскресенье',
  'sp_need': 'Для Spotify нужен вход: Профиль > Страница подключений.',
  'conn_title': 'Подключения',
  'conn_btn_t': 'Страница подключений',
  'conn_btn_s': 'Last.fm, Spotify и API-ключи',
  'conn_sp_desc': 'Нужно для видеообложек (Canvas). Требуется аккаунт Spotify.',
  'conn_connect': 'Подключить',
  'conn_disconnect': 'Отключить',
  'conn_keys': 'API-ключи',
  'conn_manage': 'Управление аккаунтом',
  'conn_test': 'Проверить Spotify',
  'conn_testing': 'Проверка…',
  'conn_q_note': 'У Spotify Canvas одно качество. Настройки качества действуют только для Apple Music и YouTube.',
  'conn_lfm_desc': 'Ваша история Last.fm читается с помощью вашего собственного API-ключа.',
  'conn_lfm_web': 'Войти через Last.fm',
  'lfm_login_t': 'Вход в Last.fm',
  'lfm_login_hint': 'Войдите на сайте Last.fm. Приложение определит ваше имя пользователя и закроет окно.',
  'lfm_web_sub': 'Ключ API не нужен: приложение использует собственный встроенный ключ.',
  'lfm_manual_hint': 'Имя пользователя не найдено автоматически. После входа введите его ниже.',
  'lfm_manual_label': 'Имя пользователя',
  'rec': 'рекомендуется',
  'not_rec': 'не рекомендуется',
  'sm_title': 'Способ подключения',
  'sm_key_t': 'Мой API-ключ',
  'sm_key_s': 'У вас собственный лимит использования, и доступно избранное.',
  'sm_builtin_t': 'Встроенный ключ',
  'sm_builtin_s': 'Нужно только имя пользователя. Лимит использования общий с другими пользователями.',
  'wl_title': 'Добро пожаловать',
  'wl_sub': 'Введите имя пользователя Last.fm и свой API-ключ.',
  'sr_from_recent': 'Из недавних запросов',
  'sr_recent': 'Недавние запросы',
  'sr_suggestions': 'Подсказки',
  'sr_recommended': 'Рекомендуем',
  'sr_best': 'Лучшие результаты',
  'cx_best_month': 'Лучший месяц',
  'cx_active_days': 'Активных дней',
  'cx_peak_hour': 'Пиковый час',
  'cx_top_artist': 'Артист №1',
  'cx_top_artists': 'Топ артистов',
  'cx_by_month': 'По месяцам',
  'cx_cumulative': 'Накопительно',
  'cx_clock': 'Часы прослушивания',
  'cx_others': 'Другие',
  'cx_artist_distribution': 'Распределение по исполнителям',
  'cx_daypart': 'Время суток',
  'cx_night': 'Ночь',
  'cx_morning': 'Утро',
  'cx_afternoon': 'День',
  'cx_evening': 'Вечер',
  'cx_intensity': 'Интенсивность дней',
  'cx_days': 'дней',
  'cx_busiest': 'Самые насыщенные дни',
  'cx_weekend': 'Будни и выходные',
  'up_title': 'Обновление',
  'up_downloading': 'Загрузка…',
  'up_perm_title': 'Нужно разрешение',
  'up_perm_body': 'Разреши установку из LastStats в настройках Android, затем вернись сюда и нажми «Повторить».',
  'up_installing': 'Открываем установку…',
  'up_restart': 'LastStats закроется и перезапустится.',
  'up_failed': 'Не удалось загрузить',
  'up_failed_body': 'Открой ссылку в браузере, чтобы установить обновление.',
  'up_retry': 'Повторить',
  'up_browser': 'Открыть в браузере',
  'up_close': 'Закрыть',
  'up_saved': 'Сохранено в «Загрузки»',
  'up_background': 'Продолжить в фоне',
  'ntf_dl_section': 'Загрузки',
  'ntf_dl_title': 'Уведомления о загрузке',
  'ntf_dl_sub': 'Индикатор прогресса при загрузках, в том числе в фоне',
  'ntf_dl_ready': 'Загрузка завершена',
  'ntf_dl_failed': 'Не удалось загрузить',
  'ntf_act_read': 'Отметить прочитанным',
  'ntf_act_read_all': 'Отметить всё прочитанным',
  'ntf_act_install': 'Установить',
  'ntf_dl_install_hint': 'Нажми, чтобы установить обновление',
  'up_open_downloads': 'Открыть «Загрузки»',
  'ic_title': 'Значок приложения',
  'ic_note': 'Значок сменится после выхода из приложения — в списке приложений. На главном экране верни приложение заново или добавь ярлык кнопкой ниже.',
  'ic_default': 'Классический',
  'ic_white': 'Светлый',
  'ic_nothing_black': 'Nothing тёмный',
  'ic_nothing_white': 'Nothing светлый',
  'ic_blue': 'Синий',
  'ic_red': 'Красный',
  'ic_pin': 'Добавить на главный экран',
  'lbl_step1_t': 'Откройте страницу с токеном',
  'lbl_step1_s': 'Войдите в ListenBrainz и скопируйте «Пользовательский токен».',
  'lbl_open': 'Открыть ListenBrainz',
  'lbl_step2_t': 'Вставьте токен',
  'lbl_paste': 'Вставить',
  'lbl_detected': 'Токен найден в буфере обмена',
  'lbl_use': 'Использовать',
  'lbl_format_ok': 'Формат токена верный',
  'lbl_format_bad': 'Токен выглядит так: xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx',
  'lbl_err_format': 'Это не токен. Не вводите имя пользователя: скопируйте «Пользовательский токен» в настройках ListenBrainz.',
  'lbl_err_invalid': 'ListenBrainz отклоняет этот токен. Проверьте, что он полный, или скопируйте новый.',
  'lbl_err_rate': 'ListenBrainz просит немного подождать. Повторите через несколько секунд.',
  'lbl_err_server': 'Сервер ListenBrainz отвечает некорректно. Повторите чуть позже.',
  'lbl_err_net': 'Не удаётся связаться с ListenBrainz. Проверьте подключение.',
  'lbl_err_after': 'Вход принят, но открыть приложение не удалось: {e}',
  'lbl_options': 'Параметры',
  'lbl_why': 'Токен ускоряет загрузку истории и позволяет добавлять треки в избранное.',
  'lbl_connected': 'Вы вошли как {u}',
  'svc_recommended': 'Рекомендуется',
  'lfm_seg_key': 'Мой ключ',
  'lfm_seg_builtin': 'Встроенный ключ',
  'lfm_seg_web': 'Сайт',
  'acct_lb_change': 'Сменить токен',
  'acct_lb_change_s': 'Вставьте новый токен ListenBrainz',
  'acct_lb_changed': 'Токен обновлён',
  'bk_keys_desc_lb': 'Выберите, какие данные входа ListenBrainz восстановить из этой копии.',
  'lbl_restore_bad': 'В этой копии нет пригодных данных входа.',
  'lbl_restored': 'Копия восстановлена',
  'lbl_step3_t': 'Войти',
  'lbl_api_lb': 'Использует ваш токен ListenBrainz. Лимит: 1 запрос в секунду, управляется автоматически.',
  'lbl_key_needed': 'Публичные ключи отключены: добавьте свой ключ API Last.fm в Настройки › Подключения.',
  'lfm_lb_sec': 'Last.fm как запасной вариант (режим ListenBrainz)',
  'lfm_lb_img': 'Изображения Last.fm',
  'lfm_lb_img_s': 'Если ни у одного другого источника нет изображения, спросить Last.fm.',
  'lfm_lb_meta': 'Данные Last.fm',
  'lfm_lb_meta_s': 'Дополняет недостающее: слушатели, прослушивания, теги, биография, похожие исполнители.',
  'lfm_lb_charts': 'Чарты и поиск Last.fm',
  'lfm_lb_charts_s': 'Используются, только если ListenBrainz ничего не вернул.',
  'lfm_lb_note': 'Данные ListenBrainz всегда в приоритете. Last.fm лишь дополняет недостающее встроенным ключом. Твоя история прослушиваний никогда не читается из Last.fm.',
  'lfm_lb_nokey': 'В этой сборке нет встроенного ключа Last.fm, поэтому использовать Last.fm здесь нельзя.',
  'lfm_lb_card': 'Используется только как запасной вариант для изображений, данных и чартов (см. переключатели выше).',
  'lfm_key_missing_build': 'В этой сборке нет встроенного ключа Last.fm (секрет LS_KEYS отсутствовал при сборке). Обновите приложение до более новой версии.',
  'api_img_sec': 'Источники изображений',
  'api_img_sub': 'Перетащите для сортировки. Используется первый включённый источник, нашедший изображение.',
  'api_vid_sec': 'Источники видео',
  'api_img_clear': 'Очистить кэш изображений (применить новый порядок)',
  'api_img_cleared': 'Кэш изображений очищен',
  'api_help': '«Запросы сегодня» — число обращений к сервисам с полуночи. «Ошибки» — неудачные обращения (сервис недоступен, доступ запрещён или нет сети). «Ограничено» — ответы «слишком много запросов» от сервиса; он на время приостанавливается.',
  'err_bad_response': 'Сервер вернул недопустимый ответ. Возможно, сервис недоступен или проходит техническое обслуживание. Повторите попытку через несколько минут.',
  'dash_offline_cache': 'Не удалось подключиться к серверу. Отображаются данные, сохранённые на этом устройстве.',
  'news_btn': 'Новости',
  'news_btn_sub': 'Сбои, техническое обслуживание и объявления',
  'news_load_failed': 'Не удалось загрузить новости. Проверьте подключение к интернету и повторите попытку.',
  'news_retry': 'Повторить попытку',
  'faq_lfm_h': 'Вопросы о Last.fm',
  'faq_lb_h': 'Вопросы о ListenBrainz',
  'ap_cov_section': 'Обложки и достижения',
  'faq_lfm_q1': 'Как получить ключ API Last.fm?',
  'faq_lfm_a1': 'Войдите в Last.fm, откройте last.fm/api/account/create, укажите название приложения и краткое описание (URL обратного вызова можно оставить пустым), затем скопируйте «ключ API», показанный на last.fm/api/accounts. Введите его в LastStats вместе с вашим именем пользователя Last.fm. Ключ принадлежит вам: у LastStats нет общего ключа.',
  'faq_lfm_q4': 'Как мои прослушивания попадают в Last.fm?',
  'faq_lfm_a4': 'LastStats только показывает ваши скробблы и сама ничего не записывает. Используйте приложение-скроббер или плеер с поддержкой Last.fm (например, Pano Scrobbler на Android), в котором выполнен вход в ваш аккаунт Last.fm.',
  'faq_lfm_q5': 'Почему не видны мои последние скробблы?',
  'faq_lfm_a5': 'Сначала убедитесь, что ваш скроббер работает: трек должен появиться в вашем профиле на last.fm. Затем потяните экран вниз, чтобы обновить LastStats. Last.fm ограничивает число запросов, которые может отправлять приложение, поэтому LastStats делает паузы между обращениями: очень большая история при первой синхронизации может загружаться долго.',
  'faq_lb_q1': 'Где найти мой пользовательский токен ListenBrainz?',
  'faq_lb_a1': 'Войдите на listenbrainz.org, откройте listenbrainz.org/settings/ и скопируйте «User token». Храните его в тайне: он идентифицирует вас. В LastStats введите ваше имя пользователя ListenBrainz (имя пользователя MusicBrainz) и токен. Он хранится только на вашем устройстве.',
  'faq_lb_q2': 'ListenBrainz бесплатный?',
  'faq_lb_a2': 'Да. ListenBrainz — проект с открытым исходным кодом некоммерческого фонда MetaBrainz, пользоваться им бесплатно. LastStats нужен только ваш пользовательский токен: создавать ключ API не требуется. Ваши прослушивания — это общедоступные данные под лицензией CC0.',
  'faq_lb_q3': 'Почему моя статистика пуста или отсутствует?',
  'faq_lb_a3': 'ListenBrainz рассчитывает статистику на собственных серверах, поэтому она может появиться с задержкой у нового аккаунта, после крупного импорта или при высокой нагрузке. В этом случае API просто отвечает, что пока ничего не готово. Сначала появляются ваши прослушивания, статистика — позже. Повторите попытку немного позже.',
  'faq_lb_q4': 'Как перенести историю Last.fm в ListenBrainz?',
  'faq_lb_a4': 'Войдите на listenbrainz.org (нужен аккаунт MusicBrainz) и откройте listenbrainz.org/import-data/, чтобы импортировать прослушивания из Last.fm. Если много людей импортируют одновременно, это может занять время. При смене сервиса LastStats также предлагает перенести скробблы, сохранённые на вашем устройстве.',
  'faq_lb_q5': 'Как отправлять прослушивания в ListenBrainz?',
  'faq_lb_a5': 'LastStats только показывает ваши прослушивания. Чтобы их записывать, используйте плеер или приложение-скроббер, совместимое с ListenBrainz, с входом по вашему токену; список поддерживаемых приложений есть на listenbrainz.org. Помните, что ваши прослушивания общедоступны.',
  'yr_ctx_month': 'Самый прослушиваемый трек ({m})',
  'yr_ctx_peak': 'Самый прослушиваемый трек в эти часы',
  'yr_ctx_artist': 'Самый прослушиваемый трек исполнителя {a}',
  'yr_ctx_disc': 'Самый прослушиваемый трек среди ваших открытий',
  'yr_bg_full': 'Изображение на весь экран',
  'yr_bg_band': 'Изображение в верхней полосе',
  'yr_bg_none': 'Без изображения',
  'yr_sum_cover': 'Обложка №1',
  'yr_sum_profile': 'Профиль',
  'yr_sum_none': 'Нет',
  'yr_open_h': '{year}: между вами и музыкой летели искры',
  'yr_open_s': 'Перемотаем назад?',
  'yr_guess_tip': 'Сделайте ставку',
  'yr_guess_ok': 'В точку! Вы хорошо знаете свои уши.',
  'yr_guess_no': 'Мимо! Вот настоящее число:',
  'yr_pack_title': 'Ваши топ-исполнители',
  'yr_pack_cards': 'Коллекционные карточки',
  'yr_pack_hint': 'Смахните вверх, чтобы открыть',
  'yr_pack_sfx': '*шшшурх*',
  'yr_rar_1': 'Легендарная',
  'yr_rar_2': 'Эпическая',
  'yr_rar_3': 'Редкая',
  'yr_myst_track': 'Узнаёте мелодию?',
  'yr_myst_album': 'Узнаёте обложку?',
  'yr_myst_btn': 'Открыть',
  'yr_myst_np': 'Загадочный трек…',
  'yr_link_h': 'Что вас связывает',
  'yr_link_s': 'Ваше общее: вы переключаетесь с **{a}** на **{b}** без перехода. У вас **{n}** общих любимых исполнителей. Впечатляет.',
  'yr_link_s1': 'Ваше общее: **{a}**. Общих любимых исполнителей: **{n}**. Это только начало!',
  'yr_total_t': 'Это был год, полный музыки',
  'yr_total_s': 'И мы посчитали…',
  'yr_total_h': 'Ваши прослушивания в {year}',
  'yr_tier_1': 'Неплохо',
  'yr_tier_2': 'Впечатляет',
  'yr_tier_3': 'Выдающийся результат',
  'yr_tier_4': 'Монументально',
  'yr_first_h': 'Ваш первый трек {year} года',
  'yr_first_s': '{d} в {t}',
  'yr_q_artists': 'Сколько разных исполнителей вы слушали в {year}?',
  'yr_q_artists_r': 'разных исполнителей',
  'yr_pack_intro': 'Ваша пятёрка любимых прячется внутри…',
  'yr_q_month': 'Какой месяц был самым насыщенным?',
  'yr_q_month_r': 'Ваш рекордный месяц. Посмотрим поближе?',
  'yr_st_t': 'Между вами и музыкой проскочила искра',
  'yr_st_s': 'Итак, какой у вас музыкальный статус?',
  'yr_st_h': 'Ваш музыкальный статус',
  'yr_st_tri': 'Любовный треугольник',
  'yr_st_tri_s': 'Не можете выбрать между **{a}** и **{b}**: разница всего **{n}** прослушиваний.',
  'yr_st_soul': 'Родственная душа',
  'yr_st_soul_s': 'Только **{a}** — это **{p}%** ваших прослушиваний. Всё серьёзно.',
  'yr_st_exp': 'Исследователь',
  'yr_st_exp_s': 'Ваш топ-10 — лишь **{p}%** прослушиваний: вы слушаете всё.',
  'yr_st_loyal': 'Верный слушатель',
  'yr_st_loyal_s': 'Ваш топ-5 — **{p}%** прослушиваний. Вы знаете, что любите.',
  'yr_twinq_t': 'Вы знали, что у вас есть близнец?',
  'yr_twinq_s': 'Музыкальный, конечно.',
  'yr_card_plays': 'Прослушивания',
  'yr_card_share': 'Доля года',
  'yr_card_since': 'С',
  'yr_card_fav': 'Любимый трек',
  'yr_card_tap': 'Нажмите на карту, чтобы вывести её вперёд',
  'yr_sound_on': 'Включить звуки',
  'yr_sound_off': 'Выключить звуки',
};
