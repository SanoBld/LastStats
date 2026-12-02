// lib/l10n/strings_fr.dart
// ══════════════════════════════════════════════════════════════════════════
//  French
// ══════════════════════════════════════════════════════════════════════════

import '../services/data_source.dart';
import "app_strings.dart";

class AppStringsFr implements AppStrings {
  const AppStringsFr();

  @override String get period7day     => 'Semaine';
  @override String get period1month   => 'Mois';
  @override String get period3month   => '3 mois';
  @override String get period6month   => '6 mois';
  @override String get period12month  => 'Année';
  @override String get periodOverall  => 'Tout';

  @override String get navDashboard => 'Accueil';
  @override String get navSearch    => 'Recherche';
  @override String get navRankings  => 'Classements';
  @override String get navCharts    => 'Graphiques';
  @override String get navHistory   => 'Historique';
  @override String get navSettings  => 'Paramètres';

  @override String get cacheTitle                  => 'Stockage';
  @override String get cacheUsage                  => 'Utilisation';
  @override String get cacheLimit                  => 'Limite de stockage';
  @override String get cacheLimitHint              => 'Quand la limite est atteinte, les images les moins récentes sont supprimées automatiquement.';
  @override String get cacheClearSection           => 'Nettoyer';
  @override String get cacheImages                 => 'Images';
  @override String get cacheImagesSubtitle         => 'Pochettes des artistes, albums et titres';
  @override String get cacheApiData                => 'Données API';
  @override String get cacheApiDataSubtitle        => 'Artistes et albums les plus écoutés, écoutes récentes…';
  @override String get cacheScrobbles              => 'Historique des scrobbles';
  @override String get cacheScrobblesSubtitle      => DataSource.lb ? 'Tout votre historique d\'écoute téléchargé depuis ListenBrainz' : 'Tout votre historique d\'écoute téléchargé depuis Last.fm';
  @override String get cacheClearBtn               => 'Vider';
  @override String get cacheConfirmScrobblesTitle  => "Supprimer l'historique ?";
  @override String get cacheConfirmScrobblesBody   => 'L\'historique complet sera supprimé. Il sera rechargé au prochain démarrage.';
  @override String get cacheConfirmAllTitle        => 'Vider tout le cache ?';
  @override String get cacheConfirmAllBody         => 'Images, données API et historique seront supprimés.';
  @override String get cacheDelete                 => 'Supprimer';

  @override String get commonArtists          => 'Artistes';
  @override String get commonAlbums           => 'Albums';
  @override String get commonTracks           => 'Titres';
  @override String get commonNoResults        => 'Aucun résultat';
  @override String get commonRetry            => 'Réessayer';
  @override String get commonCancel           => 'Annuler';
  @override String get commonApply            => 'Appliquer';
  @override String get commonPlays            => 'écoutes';
  @override String get commonListeners        => 'auditeurs';
  @override String get commonNowPlayingBadge  => 'EN COURS';
  @override String get commonNowPlayingLong   => "En cours d'écoute";
  @override String get commonRecentTracks     => 'Écoutes récentes';
  @override String get commonNoRecentTracks   => 'Aucune écoute récente';
  @override String get commonTopArtists       => 'Artistes les plus écoutés';

  @override String get rankingsTitle     => 'Classements';
  @override String get rankingsPodium    => 'Podium';
  @override String get rankingsContinued => 'Suite du classement';
  @override String get rankingsAllYears  => 'Toutes les années';

  @override String get chartsTitle             => 'Graphiques';
  @override String get chartsMonthly           => 'Scrobbles (12 mois)';
  @override String get chartsArtistDist        => 'Répartition des artistes';
  @override String get chartsMainstreamTitle   => 'Mainstream vs Pépites';
  @override String get chartsMainstreamSubtitle => 'Popularité mondiale de vos artistes favoris.';
  @override String get chartsCompute           => 'Calculer';
  @override String get chartsRecompute         => 'Recalculer';
  @override String get chartsGem               => 'Pépite';
  @override String get chartsMainstream        => 'Mainstream';
  @override String globalListeners(String count) => '$count auditeurs mondiaux';

  @override String get historyTitle          => 'Historique';
  @override String get historySubtitle       => 'Vos écoutes, jour par jour';
  @override String get historyToday          => "Aujourd'hui";
  @override String get historySelectDate     => 'Sélectionner une date';
  @override String get historyChronological  => 'Chronologique';
  @override String get historyList           => 'Liste';
  @override String get historyStats          => 'Statistiques';
  @override String get historyNoTracks       => 'Aucune écoute ce jour-là';
  @override String historyScrobbles(int n)   => '$n scrobbles';
  @override String historyArtistsCount(int n) => '$n artistes';
  @override String historyAlbumsCount(int n)  => '$n albums';
  @override String get historyTopArtists     => 'Artistes les plus écoutés';
  @override String get historyTopAlbums      => 'Albums les plus écoutés';
  @override String get historyTopTracks      => 'Titres les plus écoutés';
  @override String get historyHourTracks     => 'titre';
  @override List<String> get months => const [
    '', 'Jan', 'Fév', 'Mar', 'Avr', 'Mai', 'Juin',
    'Juil', 'Août', 'Sep', 'Oct', 'Nov', 'Déc',
  ];
  @override String dayLabel(DateTime d) {
    const jours = ['lundi','mardi','mercredi','jeudi','vendredi','samedi','dimanche'];
    const mois  = ['','janvier','février','mars','avril','mai','juin',
        'juillet','août','septembre','octobre','novembre','décembre'];
    return '${jours[d.weekday - 1]} ${d.day} ${mois[d.month]} ${d.year}';
  }

  @override String get searchTitle        => 'Recherche';
  @override String get searchProfiles     => 'Profils';
  @override String get searchHintBar      => 'Artiste, album, titre ou profil…';
  @override String get searchHintProfiles => DataSource.lb ? 'Recherchez un utilisateur ListenBrainz' : 'Recherchez un utilisateur Last.fm';
  @override String get searchHintArtists  => 'Recherchez un artiste';
  @override String get searchHintAlbums   => 'Recherchez un album';
  @override String get searchHintTracks   => 'Recherchez une chanson';
  @override String get searchTypePrompt   => 'Tapez dans la barre ci-dessus';
  @override String get searchAll          => 'Tout';
  @override String get searchFolders => 'Dossiers';
  @override String get searchFoldersHint => 'Créez un dossier pour ranger des titres, albums ou artistes.';
  @override String memberSince(String date) => 'Depuis $date';
  @override String get perDay             => 'par jour';
  @override String get activityDays       => 'jours actifs';

  @override String get dashStats           => 'Statistiques';
  @override String get dashTopTracks       => 'Titres les plus écoutés';
  @override String get dashFriends         => 'Amis';
  @override String get dashRefresh         => 'Actualiser';
  @override String get dashRefreshFriends  => 'Actualiser les amis';
  @override String get dashScrobbles       => 'scrobbles';
  @override String get dashScrobblesPerDay => 'par jour';
  @override String get dashDaysActive      => 'jours actifs';
  @override String get dashLastTrack       => 'Dernière écoute';
  @override String get dashArtist1         => 'Artiste #1';
  @override String get dashAlbum1          => 'Album #1';
  @override String get dashTrack1          => 'Titre #1';
  @override String get dashNoFriends       => 'Aucun ami trouvé';
  @override String get dashResetCache      => 'Réinitialiser le cache';
  @override String get dashResetCacheConfirm => DataSource.lb ? 'Toutes les données scrobbles mises en cache seront supprimées et retéléchargées depuis ListenBrainz.' : 'Toutes les données scrobbles mises en cache seront supprimées et retéléchargées depuis Last.fm.';

  @override String get dashFriendsActivity => DataSource.lb ? "Activité de vos amis ListenBrainz" : "Activité de vos amis Last.fm";

  @override String get settingsTitle             => 'Paramètres';
  @override String get settingsAppearance        => 'Apparence';
  @override String get settingsTheme             => 'Thème';
  @override String get settingsThemeAuto         => 'Auto';
  @override String get settingsThemeLight        => 'Clair';
  @override String get settingsThemeDark         => 'Sombre';
  @override String get settingsAccentColor       => "Couleur d'accent";
  @override String get settingsAccentAuto        => 'Auto';
  @override String get settingsCustomColor       => 'Personnalisé';
  @override String get settingsCustomColorEdit   => 'Modifier';
  @override String get settingsDynamicColor      => 'Couleur dynamique';
  @override String get settingsDayNightAccent          => 'Accent jour/nuit';
  @override String get settingsDayNightAccentToggle    => 'Couleurs différentes jour/nuit';
  @override String get settingsDayNightAccentToggleSub => "Utilise une autre couleur d'accent pour le thème sombre.";
  @override String get settingsDayNightAccentDark      => 'Couleur (thème sombre)';
  @override String get settingsDayNightUseHours        => 'Utiliser des heures précises';
  @override String get settingsDayNightUseHoursSub     => "Change de couleur selon l'heure au lieu du thème actif.";
  @override String get settingsDayNightDayStart        => 'Début du jour';
  @override String get settingsDayNightNightStart      => 'Début de la nuit';
  @override String get settingsMaterialYou       => 'Material You';
  @override String get settingsMaterialYouSub    => 'Utilise les couleurs de votre fond d\'écran Android (Android 12 et versions ultérieures)';
  @override String get settingsMusicColor        => 'Couleur depuis la musique';
  @override String get settingsMusicColorSub     => 'Reprend la couleur d\'accent de la pochette du titre en cours de lecture';
  @override String get settingsMusicColorNote    => "La couleur dominante de la pochette en cours remplace l'accent.";
  @override String get settingsMusicColorLocked  => "Désactiver Material You d'abord";
  @override String get settingsStartupPage       => 'Page de démarrage';
  @override String get settingsStartupTab        => "Onglet à l'ouverture";
  @override String get settingsDashboardSection  => 'Tableau de bord';
  @override String get settingsHeaderImage       => "Image d'en-tête";
  @override String get settingsHeaderImageSub    => "La pochette choisie s'affiche en fond de l'accueil.";
  @override String get settingsHeaderSource      => 'Source';
  @override String get settingsHeaderPeriod      => 'Période';
  @override String get settingsHeaderAnimation   => 'Transition';
  @override String get settingsHeaderAnimationSub => 'Animation lors du changement de pochette.';
  @override String get settingsHeaderBlur        => 'Flou';
  @override String get settingsHeaderBlurNone    => 'Aucun';
  @override String get settingsHeaderCustomUrl   => "URL de l'image";
  @override String get settingsHeaderCustomUrlHint => 'https://exemple.com/image.jpg';
  @override String get settingsHeaderCustomUrlSub  => "Collez l'URL directe d'une image (jpg, png, webp…).";
  @override String get settingsHeaderApply       => 'Appliquer';
  @override String get settingsHeaderFallback    => 'Image par défaut';
  @override String get settingsHeaderFallbackSub => 'Image affichée dans l\'en-tête quand aucune musique n\'est en cours.';
  @override String get settingsHeaderFallbackUrlLabel => "URL de l'image par défaut";
  @override String get settingsVisibleSections   => 'Sections visibles';
  @override String get settingsNowPlayingSection => 'En cours de lecture';
  @override String get settingsStatsSection      => 'Statistiques';
  @override String get settingsTopArtistsSection => 'Artistes les plus écoutés';
  @override String get settingsTopTracksSection  => 'Titres les plus écoutés';
  @override String get settingsFriendsSection    => 'Amis';
  @override String get settingsFriendsSectionSub => DataSource.lb ? 'Activité de vos amis ListenBrainz' : 'Activité de vos amis Last.fm';
  @override String get settingsAccount           => 'Compte';
  @override String get settingsConnectedProfile  => DataSource.lb ? 'Profil ListenBrainz connecté' : 'Profil Last.fm connecté';
  @override String get settingsLogout            => 'Se déconnecter';
  @override String get settingsLogoutTitle       => 'Se déconnecter ?';
  @override String get settingsLogoutContent     => 'Vos identifiants seront supprimés.';
  @override String get settingsLogoutConfirm     => 'Déconnecter';
  @override String get settingsBackup            => 'Sauvegarde & restauration';
  @override String get settingsExport            => 'Exporter les paramètres';
  @override String get settingsExportSub         => 'Copie vos réglages au format JSON dans le presse-papiers, pour les conserver ou les partager';
  @override String get settingsImport            => 'Restaurer une sauvegarde';
  @override String get settingsImportSub         => 'Restaure vos réglages à partir d\'un JSON exporté précédemment';
  @override String get settingsBackupInfo        => 'Inclut : thème, couleurs, clé API, pseudo, en-tête, favoris. Compatible entre versions.';
  @override String get settingsUpdates           => 'Mises à jour';
  @override String get settingsAutoUpdate        => 'Vérification automatique';
  @override String get settingsAutoUpdateSub     => 'Recherche une nouvelle version en arrière-plan, une fois par jour.';
  @override String get settingsCheckNow          => 'Vérifier maintenant';
  @override String get settingsUpToDate          => 'À jour';
  @override String settingsUpdateAvailable(String v) => 'v$v disponible';
  @override String get settingsCheckFailed       => 'Impossible de vérifier les mises à jour. Vérifiez votre connexion internet et réessayez.';
  @override String settingsUpdateBanner(String v) => 'Mise à jour v$v';
  @override String get settingsDownload          => 'Télécharger';
  @override String get settingsViewRelease       => 'Voir';
  @override String get settingsAbout             => 'À propos';
  @override String get settingsVersion           => 'Version';
  @override String get settingsWebVersion        => 'Version web';
  @override String get settingsWebVersionSub     => 'sanobld.github.io/LastStats';
  @override String get settingsSourceCode        => 'Code source';
  @override String get settingsSourceCodeSub     => 'github.com/SanoBld/LastStats-App';
  @override String get settingsLanguage          => 'Langue';
  @override String get settingsAboutProjectDesc  => 'LastStats est un projet personnel open-source. Il peut contenir des bugs.';
  @override String get settingsAboutSupport      => 'Soutenir le projet';
  @override String get settingsAboutSupportSub   => '⭐ Laisser une étoile sur GitHub';
  @override String get settingsFaq               => 'FAQ';

  @override String get headerNowPlaying  => 'Musique en cours';
  @override String get headerTopTrack    => 'Titre #1';
  @override String get headerTopAlbum    => 'Album #1';
  @override String get headerTopArtist   => 'Artiste #1';
  @override String get headerCustomImage => 'Image perso.';
  @override String get headerThemeColor  => 'Couleur du thème';
  @override String get headerAnimNone    => 'Aucune';
  @override String get headerAnimFade    => 'Fondu';
  @override String get headerAnimSlide   => 'Glissement';
  @override String get headerAnimZoom    => 'Zoom';
  @override String get headerPeriodWeek  => 'Semaine';
  @override String get headerPeriodMonth => 'Mois';
  @override String get headerPeriodAllTime => 'Depuis toujours';

  @override String get colorPickerTitle       => 'Couleur personnalisée';
  @override String get colorPickerHue         => 'Teinte';
  @override String get colorPickerSaturation  => 'Saturation';
  @override String get colorPickerBrightness  => 'Luminosité';
  @override String get colorPickerQuickColors => 'Couleurs rapides';
  @override String get colorPickerInvalid     => 'Format invalide';
  @override String get colorCustomTooltip     => 'Personnalisé';

  @override String get exportTitle      => 'Exporter les paramètres';
  @override String get exportFilename   => 'Nom du fichier';
  @override String get exportJsonContent => 'Contenu JSON';
  @override String get exportInfo       => 'Copiez ce JSON, collez-le dans un fichier texte et nommez-le avec .json';
  @override String get exportCopy       => 'Copier le JSON';
  @override String get exportCopied     => 'Copié !';
  @override String get importTitle      => 'Restaurer une sauvegarde';
  @override String get importHintLabel  => 'Collez ici votre sauvegarde LastStats.';
  @override String get importEmpty      => 'Rien à importer : le champ est vide. Collez le JSON exporté depuis LastStats.';
  @override String get importInvalidJson  => 'JSON invalide.';
  @override String get importUnknownFile  => 'Fichier non reconnu.';
  @override String get importInvalidFormat => 'Format invalide.';
  @override String get importSuccess    => 'Paramètres restaurés avec succès ✓';
  @override String get importRestore    => 'Restaurer';

  @override String get setupImportJson      => 'Importer JSON';
  @override String get setupImportHintLabel => 'Collez le contenu de votre fichier JSON ci-dessous.';
  @override String get setupImportNote      => '{ "username": "…", "api_key": "…" }';
  @override String get setupImportFormat    => '{ "username": "...", "api_key": "..." }';
  @override String get setupInvalidFields   => 'JSON invalide : champs "username" ou "api_key" manquants.';

  @override String get detailTracklist       => 'Titres';
  @override String get detailAlbumLabel      => 'Album';
  @override String get detailDuration        => 'Durée';
  @override String get detailTopTracks       => 'Titres populaires';
  @override String get detailTopAlbums       => 'Albums populaires';
  @override String get detailBioReadMore     => 'Lire la suite';
  @override String get detailBioReadLess     => 'Réduire';
  @override String get detailUserPlays       => 'vos écoutes';
  @override String get detailGlobalPlays      => 'écoutes totales';
  @override String get detailUserRank        => 'classement';
  @override String get detailUserRankNA      => 'N/A';
  @override String get detailGlobalListeners => 'auditeurs';
  @override String get detailPeriod          => 'Période';
  @override String get detailBiography       => 'Biographie';
  @override String get detailGlobalListenersLabel => 'Auditeurs';
  @override String get detailTranslate       => 'Traduire';
  @override String get detailShowOriginal    => 'Voir l\'original';
  @override String get detailLyrics          => 'Paroles';
  @override String get detailLyricsNotFound  => 'Paroles non disponibles';
  @override String get detailCopyLyrics      => 'Copier les paroles';
  @override String get detailLyricsCopied    => 'Paroles copiées';

  @override String get detailShoutbox => 'Discussion Last.fm';
  @override String get detailShoutboxReply => 'Répondre';  @override String get dashPerWeek           => 'par semaine';

  @override String get onboardSkip             => 'Passer';
  @override String get onboardNext             => 'Suivant';
  @override String get onboardFinish           => 'Terminer';
  @override String get onboardBack             => 'Retour';
  @override String get onboardAppearanceTitle  => 'Personnalisez votre style';
  @override String get onboardAppearanceSub    => 'Choisissez le thème clair ou sombre, la couleur d\'accent et les options d\'affichage.';
  @override String get onboardNotifTitle       => 'Restez informé';
  @override String get onboardNotifSub         => 'Choisissez les notifications que vous voulez recevoir et si le téléphone doit vibrer.';
  @override String get onboardFavTitle         => 'Vos profils favoris';
  @override String get onboardFavSub           => DataSource.lb ? 'Ajoutez des amis ListenBrainz pour retrouver rapidement leurs profils depuis l\'application.' : 'Ajoutez des amis Last.fm pour retrouver rapidement leurs profils depuis l\'application.';
  @override String get onboardFavHint          => DataSource.lb ? 'Nom d\'utilisateur ListenBrainz' : 'Nom d\'utilisateur Last.fm';
  @override String get onboardFavAdd           => 'Ajouter';
  @override String get onboardFavEmpty         => 'Aucun favori pour l\'instant';
  @override String get onboardFavSearchHint    => DataSource.lb ? 'Rechercher un profil ListenBrainz…' : 'Rechercher un profil Last.fm…';
  @override String get onboardFavNoResults     => 'Aucun profil trouvé';
  @override String get onboardFavFriendsTitle  => DataSource.lb ? 'Vos amis ListenBrainz' : 'Vos amis Last.fm';
  @override String get onboardFavNoFriends     => "Aucun ami trouvé sur ce compte";
  @override String get onboardFavSelected      => 'Favoris sélectionnés';
  @override String get onboardDashTitle        => 'Votre tableau de bord';
  @override String get onboardDashSub          => 'Choisissez les sections à afficher sur l\'écran d\'accueil. Vous pourrez les modifier plus tard dans les réglages.';
  @override String get onboardStartupTitle     => 'Écran de démarrage';
  @override String get onboardStartupSub       => 'Choisissez l\'onglet qui s\'ouvre en premier au lancement de l\'application.';
  @override String get onboardPlatformTitle    => 'Vous écoutez sur quoi ?';
  @override String get onboardPlatformSub      => 'Indiquez où vous écoutez votre musique. L\'application affichera uniquement les liens utiles sur les pages des titres, des artistes et des albums.';
  @override String get platformLastfm          => 'Last.fm';
  @override String get platformSpotify         => 'Spotify';
  @override String get platformYtMusic         => 'YouTube Music';
  @override String get platformOther           => 'Autre / tout afficher';
  @override String get settingsMusicPlatform          => 'Plateforme musicale';
  @override String get settingsMusicPlatformSub       => 'Affiche uniquement les liens de votre service musical sur les pages artiste, album et titre';
  @override String get settingsShowAllPlatformLinks    => 'Toujours tout afficher';
  @override String get settingsShowAllPlatformLinksSub => DataSource.lb ? 'Ignore le filtre et montre tous les liens (ListenBrainz, Spotify, YT Music, Web)' : 'Ignore le filtre et montre tous les liens (Last.fm, Spotify, YT Music, Web)';
  @override String get onboardUpdatesTitle     => 'Mises à jour';
  @override String get onboardUpdatesSub       => 'L\'application vérifie automatiquement si une nouvelle version est disponible.';
  @override String get onboardPreview             => 'Aperçu';
  @override String get onboardPreviewButton       => 'Bouton';
  @override String get onboardPreviewOutline      => 'Bouton principal';
  @override String get onboardPreviewText         => 'Texte exemple';
  @override String get onboardPreviewBubble       => 'Bulle';
  @override String get onboardDisplay             => 'Affichage';
  @override String get onboardOledTitle           => 'Noir OLED';
  @override String get onboardOledSub             => 'Le fond devient complètement noir en mode sombre, ce qui économise la batterie sur les écrans OLED.';
  @override String get onboardArtworkColorTitle   => 'Couleur depuis la pochette';
  @override String get onboardArtworkColorSub     => 'La couleur d\'accent de l\'application s\'adapte automatiquement à la pochette du morceau en cours de lecture.';
  @override String get onboardNewsTitle           => 'Notifications d\'actualités';
  @override String get onboardNewsSub             => 'Vous êtes prévenu lorsqu\'une nouvelle fonction est ajoutée ou qu\'un problème est corrigé.';
  @override String get onboardNewsBadgeTitle      => 'Pastille d\'actualités';
  @override String get onboardNewsBadgeSub        => 'Une pastille apparaît sur la cloche de l\'accueil quand il y a une nouveauté à lire.';
  @override String get onboardHapticTitle         => 'Retour haptique';
  @override String get onboardHapticSub           => 'Le téléphone vibre légèrement lorsque vous touchez les boutons et les éléments importants.';
  @override String get onboardRecaps              => 'Récapitulatifs';
  @override String get onboardDailyRecapTitle     => 'Récap quotidien';
  @override String get onboardDailyRecapSub       => 'Chaque jour, recevez un résumé de ce que vous avez écouté.';
  @override String get onboardWeeklyRecapTitle    => 'Récap hebdomadaire';
  @override String get onboardWeeklyRecapSub      => 'Chaque semaine, recevez la liste de vos artistes, albums et titres les plus écoutés.';
  @override String get onboardMilestonesSection   => 'Jalons de scrobbles';
  @override String get onboardMilestonesTitle     => 'Jalons';
  @override String get onboardMilestonesSub       => 'Une notification vous félicite lorsque votre nombre d\'écoutes atteint un chiffre rond.';
  @override String get onboardGrandMilestonesTitle => 'Grands jalons';
  @override String get onboardGrandMilestonesSub   => 'Une célébration spéciale s\'affiche lorsque vous atteignez un très grand nombre d\'écoutes.';
  @override String get onboardDynamicColorSub      => 'L\'application reprend les couleurs de votre fond d\'écran. Cette option est disponible à partir d\'Android 12.';
  @override String get onboardBetaTitle            => 'Mises à jour bêta';
  @override String get onboardBetaSub              => 'Recevez les versions de test avant tout le monde. Elles peuvent contenir des bogues.';

  @override String get notifDetailTitle            => 'Notification';
  @override String get notifDetailOpenLink         => 'Ouvrir le lien';

  @override String get settingsCheckingUpdates     => 'Vérification des mises à jour…';
  @override String get settingsTapToDownload       => 'Touchez pour télécharger';

  @override String get detailLookingForPreview     => "Recherche d'un extrait…";
  @override String get detailPreview30Sec          => 'Extrait · 30 sec';

  @override String get setupTagline                => DataSource.lb ? 'Vos stats ListenBrainz, réinventées.' : 'Vos stats Last.fm, réinventées.';
  @override String get setupAnalyseProfile         => 'Analyser un profil';
  @override String get setupConnecting             => 'Connexion…';
  @override String get setupStartAnalysis          => "Lancer l'analyse";
  @override String get setupOr                     => 'ou';
  @override String setupWelcome(String username)   => 'Bienvenue, $username\u00a0!';
  @override String get setupUsernameLabel          => 'Pseudo Last.fm';
  @override String get setupApiKeyLabel            => 'Clé API Last.fm';
  @override String get setupApiKeyHint             => 'Clé hexadécimale de 32 caractères';
  @override String get setupApiKeyPrivacyNote      => 'Votre clé est enregistrée uniquement sur cet appareil et n\'est jamais transmise à un tiers.';
  @override String get setupRememberMe             => 'Se souvenir de moi';
  @override String get setupGetApiKey              => 'Obtenir une clé API gratuitement';
  @override String setupScrobblesToImport(String c) => '$c scrobbles à importer';
  @override String get setupWelcomeBanner          => 'Bienvenue sur LastStats\u00a0!';
  @override String get setupOneTimeImportNote      => 'Import unique, les prochains lancements seront instantanés.';

  @override String get dashTapToDownload           => 'Touchez pour télécharger.';
  @override String dashUpdateTitle(String version, bool isBeta) =>
      '${isBeta ? "Bêta" : "Nouvelle"} mise à jour : v$version';
  @override String get dashWeekLabel               => 'CETTE SEMAINE';
  @override String get dashMonthLabel              => 'CE MOIS';
  @override String get dashYearLabel               => 'CETTE ANNÉE';
  @override String get dashTopArtistLabel          => 'Artiste le plus écouté';
  @override String get dashTopTrackLabel           => 'Titre le plus écouté';
  @override String get dashScrobblesLabel          => 'Scrobbles';
  @override String get newsTypeFeatures            => 'Fonctions';
  @override String get newsTypeFixes               => 'Correctifs';
  @override String get newsTypeUpdates             => 'Mises à jour';
  @override String get newsTypeAlerts              => 'Alertes';
  @override String get newsTypeInfo                => 'Infos';
  @override String get newsWhatsNew                => 'Actualités';
  @override String newsItemsCount(int n)           => '$n ${n > 1 ? "éléments" : "élément"}';
  @override String get newsFilters                 => 'Filtres';
  @override String get newsAll                     => 'Tous';
  @override String get newsAnyDate                 => 'Toute date';
  @override String get newsNoNewsYet               => "Pas d'actualité pour le moment";
  @override String get settingsNotifications        => 'Notifications';
  @override String get settingsCache                 => 'Cache';
  @override String get settingsCardAppearanceSub     => 'Thème, accent, disposition, Material You';
  @override String get settingsCardDashboardSub      => 'Image d\'en-tête, sections visibles, cartes de stats';
  @override String get settingsCardStartupSub        => 'Onglet affiché au démarrage';
  @override String get settingsCardNotificationsSub  => 'Jalons, récaps quotidiens & hebdo';
  @override String get settingsSync                  => 'Synchronisation';
  @override String get settingsCardSyncSub           => 'Synchro auto des scrobbles en arrière-plan';
  @override String get settingsCardAccountSub        => DataSource.lb ? 'Profil ListenBrainz connecté, déconnexion' : 'Profil Last.fm connecté, déconnexion';
  @override String get settingsCardCacheSub          => 'Historique, images, données API';
  @override String get settingsCardBackupSub         => 'Exporter et restaurer vos paramètres';
  @override String get settingsCardUpdatesSub        => 'Vérifier les nouvelles versions';
  @override String get settingsCardAboutSub          => 'Version, code source, crédits';
  @override String get settingsCardFaqSub            => 'Scrobbling, plateformes, open source';
  @override String get settingsRestartNotice => "Certains paramètres nécessitent un redémarrage de l'app pour être pleinement appliqués.";
  @override String get syncPageTitle           => 'Synchronisation des scrobbles';
  @override String get syncAutoTitle           => 'Synchro automatique';
  @override String get syncAutoSubtitle        => "Synchronise l'historique en arrière-plan à intervalle régulier";
  @override String get syncFrequencyLabel      => 'Fréquence';
  @override String syncFrequencyHours(int h)   => 'Toutes les ${h}h';
  @override String get syncFrequencyDaily      => 'Une fois par jour';
  @override String get syncManualTitle         => 'Synchronisation manuelle';
  @override String get syncNowButton           => 'Synchroniser maintenant';
  @override String get syncInProgress          => 'Synchronisation en cours…';
  @override String get syncLastSyncLabel       => 'Dernière synchro';
  @override String get syncNeverLabel          => 'Jamais';
  @override String get syncTotalScrobblesLabel => 'Scrobbles en cache';
  @override String syncNewScrobblesFound(int n) => n == 0 ? 'Aucun nouveau scrobble' : '$n nouveau(x) scrobble(s) trouvé(s)';
  @override String get syncUpToDateMsg         => 'Historique à jour : aucun nouveau scrobble à télécharger';
  @override String get syncNotifNote           => 'Une notification avec la progression s\'affiche pendant la synchro complète.';
  @override String get pcModeLayout      => 'Disposition';
  @override String get pcModeNavLayout   => 'Disposition de navigation';
  @override String get pcModeAuto        => 'Auto';
  @override String get pcModeSideRail    => 'Barre latérale';
  @override String get pcModeBottomBar   => 'Barre du bas';
  @override String get pcModeHintAuto    => 'Barre latérale sur grand écran (≥ 720 dp), barre du bas sur petit écran.';
  @override String get pcModeHintOn      => "Toujours utiliser la barre de navigation latérale, quelle que soit la taille de l'écran.";
  @override String get pcModeHintOff     => "Toujours utiliser la barre de navigation du bas, quelle que soit la taille de l'écran.";
  @override String get aboutTagline               => DataSource.lb ? 'Votre compagnon de stats ListenBrainz' : 'Votre compagnon de stats Last.fm';
  @override String get aboutAppInfo                => 'Informations sur l\'application';
  @override String get aboutScrobbleDownloader     => 'Téléchargeur de scrobbles';
  @override String get aboutScrobbleDownloaderSub  => 'Téléchargez tout votre historique de scrobbles et enregistrez-le dans un fichier';
  @override String get aboutPoweredBy              => 'Propulsé par';
  @override String get aboutImageDisclaimer        => 'Les images des artistes, albums et titres sont récupérées automatiquement depuis ces sources et peuvent parfois être incorrectes ou ne pas correspondre au contenu réel.';
  @override String get aboutFooter                 => 'Fait avec ❤️ · Non affilié à Last.fm';

  @override String updatesPublishedOn(String date) => 'Publié le $date';
  @override String get updatesCurrentVersion       => 'Version actuelle';
  @override String get updatesBetaTitle            => 'Mises à jour bêta';
  @override String get updatesBetaSub              => 'Recevoir les versions pré-publiées en avant-première';

  @override String get backupWhatsIncluded         => 'Ce qui est inclus';
  @override String get backupDownloadFile          => 'Téléchargez un fichier .json';
  @override String get backupChooseFile            => 'Choisir un fichier de sauvegarde';
  @override String get backupFileSaved             => 'Sauvegarde enregistrée';
  @override String get backupFileSaveFailed        => 'Impossible d\'enregistrer le fichier de sauvegarde. Vérifiez l\'espace libre et que l\'application peut écrire dans le dossier, puis réessayez.';
  @override String get setupRestoreBackup          => 'Restaurer une sauvegarde';
  @override String get setupRestoreBackupSub       => 'Retrouvez votre compte et vos réglages à partir d\'un fichier de sauvegarde au format .json.';
  @override String get backupRestoreKeysTitle => "Restaurer les clés API";
  @override String get backupRestoreKeysDesc => "Choisissez les clés Last.fm à restaurer depuis cette sauvegarde.";
  @override String get backupRestoreApiKeyLabel => "Clé API";
  @override String get backupRestoreSecretKeyLabel => "Clé secrète";
  @override String get backupIncludeFoldersLabel => 'Inclure les dossiers';
  @override String get backupIncludeFoldersDesc => 'Emportez vos dossiers de titres et leur contenu.';
  @override String get backupIncludeKeysDesc => "Inclure les clés dans le fichier exporté";

  @override String get backupIncludeThemesLabel => 'Exporter les thèmes';
  @override String get backupIncludeThemesDesc => 'Permet de partager juste l\'apparence (couleurs, style) avec quelqu\'un d\'autre.';

  @override String get backupAutoTitle => 'Sauvegarde automatique';
  @override String get backupAutoEnableLabel => 'Activer la sauvegarde automatique';
  @override String get backupAutoEnableDesc => 'Enregistre une sauvegarde toute seule, à l\'intervalle choisi ci-dessous.';
  @override String get backupAutoFreqLabel => 'Fréquence';
  @override String get backupAutoFreqDaily => 'Tous les jours';
  @override String get backupAutoFreqWeekly => 'Toutes les semaines';
  @override String get backupAutoFreqMonthly => 'Tous les mois';
  @override String get backupAutoFreqYearly => 'Tous les ans';
  @override String get backupAutoFolderLabel => 'Dossier de sauvegarde';
  @override String get backupAutoFolderDefault => 'Dossier par défaut de l\'application';
  @override String backupAutoNextLabel(String date) => 'Prochaine sauvegarde : $date';  @override String get backupIncludeScrobblesLabel => 'Inclure tout l\'historique';
  @override String get backupIncludeScrobblesDesc => 'Ajoutez tous vos titres écoutés depuis le début (peut être volumineux).';

  @override String get backupScrobblesSlowWarning => 'Cela peut prendre du temps et être moins rapide qu\'une sauvegarde normale.';  @override String backupExportedOn(String date) => 'Sauvegarde du $date';
  @override String get backupScrobblesErrorTitle => 'Erreur dans l\'historique';
  @override String get backupScrobblesErrorDesc => 'Certaines années de l\'historique semblent corrompues dans ce fichier. Que voulez-vous faire ?';
  @override String get backupScrobblesKeepAnyway => 'Continuer quand même';
  @override String get backupScrobblesCancel => 'Annuler l\'historique';
  @override String get backupScrobblesSkipRefetch => 'Ignorer et retélécharger en ligne';  @override String get settingsCrashLog => 'Journal d\'erreurs';
  @override String get backupCrashLogDesc => 'Enregistre les erreurs rencontrées par l\'app, utile pour signaler un bug.';
  @override String get backupCrashLogShare => 'Partager le journal';
  @override String get backupCrashLogClear => 'Vider le journal';
  @override String get backupCrashLogEmpty => 'Aucune erreur enregistrée';
  @override String get backupCrashLogCleared => 'Journal vidé';
  @override String get backupCrashLogClearConfirm => 'Vider le journal d\'erreurs ?';

  @override String get faqSectionLabel             => 'Questions fréquentes';
  @override String get backupOverwriteWarning => 'Restaurer une sauvegarde écrasera vos paramètres actuels.';
  @override String get faqOpenSourceBadge => 'LastStats est un projet gratuit et open source réalisé avec ❤️ par SanoBld.';
  @override String get cacheUnlimited     => 'Illimité';
  @override String get cacheTotalUsed     => 'Espace utilisé';
  @override String get cacheScrobblesShort => 'Historique';
  @override String get restartHintFeatures => "Certaines fonctionnalités nécessitent un redémarrage de l'app pour s'appliquer.";
  @override String get reorderCardsTitle   => 'Réordonner les cartes';
  @override String get commonSave          => 'Enregistrer';
  @override String get dashFallbackWhenNoMusic   => "Quand aucune musique n'est en cours";
  @override String get dashFallbackChooseDisplay => "Choisissez ce qui s'affiche en arrière-plan à la place";
  @override String get dashFallbackPeriodLabel   => 'Période du #1 affiché';
  @override String get fallbackPeriod1Week       => '1 semaine';
  @override String get fallbackPeriod1Month      => '1 mois';
  @override String get fallbackPeriodAllTime     => 'Tout le temps';
  @override String get fallbackTypeNothing       => 'Rien';
  @override String get fallbackTypeTopTrack      => 'Titre #1';
  @override String get fallbackTypeTopAlbum      => 'Album #1';
  @override String get fallbackTypeTopArtist     => 'Artiste #1';
  @override String get fallbackTypeCustomImage   => 'Image perso.';
  @override String fallbackWillShow(String detail) => 'Affichera : $detail';
  @override String get fallbackWillShowCustomUrl => "Affichera : URL d'image personnalisée";

  @override String get dashAnimationBlurSection  => 'Animation & Flou';
  @override String get dashMusicAnimationTitle   => 'Fond animé musique';
  @override String get dashMusicAnimationSub     => 'Quand une musique joue, l\'image de l\'en-tête devient un fond vivant : flou, dérive des couleurs et respiration douce.';
  @override String get dashMusicAnimationInfo    => 'Le flou est automatique dans ce mode (le curseur n\'agit pas). Si la pochette vidéo est active, elle passe par-dessus et le fond se met en pause.';

  @override String get settingsTopAlbumsSection  => 'Albums les plus écoutés';
  @override String get dashRecentPlaysLabel      => 'Écoutes récentes';
  @override String get dashStatCardsSectionLabel => 'Cartes de statistiques';
  @override String get dashStatCardsHeading      => 'Cartes de stats';
  @override String get dashStatCardsSub          => 'Choisissez les cartes affichées dans le bloc statistiques.';
  @override String get settingsDashboardChartSection => 'Graphique de l\'accueil';
  @override String get dashChartCalendarLabel => 'Calendrier musical';
  @override String get dashChartMonthlyLabel => 'Barres mensuelles';
  @override String get settingsDisplayNameSection => 'Nom personnalisé';
  @override String get settingsDisplayNameLabel => "Comment voulez-vous qu'on vous appelle ?";
  @override String get settingsDisplayNameHint => 'Ex. Noham — laissez vide pour utiliser votre nom de compte';
  @override String get newsSearchHint => 'Rechercher dans les actualités…';
  @override String get aboutOpenSourceLibs => 'Bibliothèques open source';
  @override String get aboutOpenSourceLibsSub => "Tous les packages Flutter utilisés pour construire l'app.";
  @override String get aboutLicenseSection => 'Licence';
  @override String get aboutLicenseText => "Ce projet est publié sous licence GNU GPL v3 : vous pouvez l'utiliser, le modifier et le redistribuer librement, à condition que les œuvres dérivées restent open source sous la même licence et que mon nom soit cité.";
  @override String get aboutLicenseLink => 'Voir la licence complète';
  @override String get languageAiNote => 'Les traductions ont été générées par IA et peuvent contenir des imprécisions.';
  @override String get aboutAiDevNote => "L'IA a aussi été utilisée pour le développement de cette app.";
  @override String get notifWorkManagerInfo => "Les notifications tournent en arrière-plan via WorkManager. L'app n'a pas besoin d'être ouverte. Une connexion internet est nécessaire.";
  @override String get notifIntervalTitle       => 'Tous les X scrobbles';
  @override String get notifIntervalSubtitle    => 'Recevez une notification chaque fois que vous ajoutez un certain nombre de scrobbles';
  @override String get notifRecapsSection       => 'Récapitulatifs';
  @override String get notifDailyRecapSubtitle  => 'Scrobbles du jour + artiste favori';
  @override String get notifWeeklyRecapSubtitle => 'Scrobbles de la semaine + artiste favori';
  @override String get notifNewsSection         => 'Actualités';
  @override String get notifSyncSection         => 'Synchronisation';
  @override String get notifSyncTitle           => 'Notifications de synchro';
  @override String get notifSyncSubtitle        => "Alerte quand une synchro de l'historique se termine";
  @override String get notifSyncDetailTitle     => 'Détail de la progression';
  @override String get notifSyncDetailSubtitle  => "Afficher l'avancement (année en cours, compteur) pendant la synchro";
  @override String get notifNewsSubtitle        => 'Soyez notifié des nouveautés, correctifs et annonces';
  @override String get notifBadgeOnDashboard    => "Pastille sur l'accueil";
  @override String get notifBadgeSubtitle       => 'Affiche une pastille sur la cloche d\'actualités quand des annonces n\'ont pas été lues';
  @override String get notifTestLabel           => 'Test';
  @override String get notifPermissionDisabledTitle => 'Notifications désactivées';
  @override String get notifPermissionDisabledBody  => 'Autorisez les notifications dans les réglages du système pour que LastStats puisse vous envoyer récaps, jalons et actualités.';
  @override String get notifGrantPermission     => 'Autoriser';
  @override String get notifThresholdIntro      => 'Une notification spéciale à chacun de ces paliers :';
  @override List<String> get notifThresholdMessages => const [
    "Vos 1 000 premiers scrobbles. L'aventure commence. 🎵",
    'Vous passez les cinq chiffres ! 🎉',
    'Vous êtes un vrai accro à la musique. 🔥',
    'Un million de scrobbles. C\'est légendaire. 🎸',
  ];
  @override String get notifIntervalDescription => 'Vous serez notifié chaque fois que vous atteignez X nouveaux scrobbles';
  @override String get notifCustomValueLabel    => 'Valeur personnalisée';
  @override String get notifTimeNotifyAt        => 'Notifier à';
  @override String get notifDayOfWeek           => 'Jour de la semaine';
  @override List<String> get weekdaysShort => const ['Lun', 'Mar', 'Mer', 'Jeu', 'Ven', 'Sam', 'Dim'];
  @override List<String> get weekdaysNarrow => const ['L', 'M', 'M', 'J', 'V', 'S', 'D'];
  @override String get weekAbbrev => 'S';
  @override String get notifSendTest            => 'Envoyer une notification test';
  @override String get notifSentCheckBar        => 'Vérifiez la barre de notifs !';
  @override String get notifMakeSureWorks       => 'Vérifiez que les notifications fonctionnent bien sur votre téléphone.';
  @override String get notifSentBang            => 'Envoyé !';
  @override String get notifSendButton          => 'Envoyer';
  @override String get apVisualStyle             => 'Style visuel';
  @override String get apStyleDefault            => 'Défaut';
  @override String get apNothingAccentLabel      => 'Accent';
  @override String get apNothingClassic          => 'Classique';
  @override String get apRedOnlyDesc             => 'Rouge uniquement';
  @override String get apNothingMixed            => 'Mixte';
  @override String get apRedYellowDesc           => 'Rouge + touches jaunes';
  @override String get apNothingActiveBanner     => 'Style Nothing OS actif. Accent, couleur dynamique et couleur musicale sont désactivés.';
  @override String get apNothingOledInherent     => 'Le mode sombre Nothing est nativement OLED noir. Le réglage OLED est inutile.';
  @override String get apOledTitle               => 'Thème noir OLED';
  @override String get apOledBuiltIntoNothing    => 'Intégré au mode sombre Nothing';
  @override String get apOledPureBlack           => 'Fonds noirs purs quand le mode sombre est actif';
  @override String get apCustomColorTooltip      => 'Couleur personnalisée';
  @override String get apColorWhenNothingPlays   => 'Couleur quand rien ne joue';
  @override String get apColorWhenNothingPlaysSub => "Accent utilisé quand aucune piste n'est en cours";
  @override String get apKeepLastArtworkTitle    => 'Garder la dernière couleur';
  @override String get apKeepLastArtworkSub      => 'Conserver la couleur de la dernière pochette plutôt qu\'une image de secours';
  @override String get apDetailPagesSection      => 'Fiches détail';
  @override String get apArtworkColorTheme       => "Thème couleur de la pochette";
  @override String get apArtworkColorThemeSub    => "Les fiches adaptent leurs couleurs à la couleur dominante de la pochette";
  @override String get apNavBarSection           => 'Barre de navigation';
  @override String get apShowTabLabels           => 'Afficher les libellés';
  @override String get apShowTabLabelsSub        => 'Afficher les noms des onglets sous les icônes';
  @override String get apInteractionsSection     => 'Interactions';
  @override String get apHapticFeedbackSub       => 'Vibrations sur les appuis, sélections et gestes';
  @override String get acctRemoveTitle          => 'Supprimer le compte ?';
  @override String acctRemoveBody(String username) => 'Supprimer @$username de vos comptes ?';
  @override String get acctRemoveAction         => 'Supprimer';
  @override String get acctAlreadyAddedOrFull   => 'Ce compte est déjà ajouté ou la liste est pleine.';
  @override String acctAddedSuccess(String username) => '@$username ajouté avec succès.';
  @override String get acctLogoutAllBody        => "Tous les comptes seront supprimés, vous retournerez à l'écran de configuration.";
  @override String acctMyAccounts(int count, int max) => 'Mes comptes ($count/$max)';
  @override String get acctActive               => 'Actif';
  @override String get acctTapSwitchToActivate  => 'Touchez "Activer" pour basculer';
  @override String get acctSwitch               => 'Activer';
  @override String get acctAddAnAccount         => 'Ajouter un compte';
  @override String acctSlotsRemaining(int n)    => '$n emplacement(s) restant(s)';
  @override String acctMaxReached(int max)      => 'Maximum de $max comptes atteint.';
  @override String get acctApiKeyInfo           => 'Chaque compte peut utiliser une clé API différente ou la même, vous la trouvez sur last.fm/api/accounts.';
  @override String get acctLastfmProfileSection => 'Profil Last.fm';
  @override String get acctViewOnLastfm         => 'Voir sur Last.fm';
  @override String get acctDangerZone           => 'Zone de danger';
  @override String get acctLogoutAllSub         => 'Supprimer tous les comptes et revenir à la configuration.';
  @override String get acctUsernameRequired     => 'Le pseudo est requis.';
  @override String get acctApiKeyRequired       => 'La clé API est requise.';
  @override String get acctUsernameLabel        => 'Pseudo Last.fm';
  @override String get acctSameApiKey           => 'Même clé API que le compte actif';
  @override String get acctApiKeyLabel          => 'Clé API';
  @override String get acctAdd                  => 'Ajouter';
  @override String get languageChangeNote => "La langue change immédiatement dans toute l'application.";
  @override String get dashTotalScrobblesLabel  => 'Total de scrobbles';
  @override String get dashMemberSinceLabel     => 'Membre depuis';
  @override String get dashCountryLabel         => 'Pays';
  @override String get dashArtistWeekLabel      => 'Artiste #1 (semaine)';
  @override String get dashAlbumWeekLabel       => 'Album #1 (semaine)';
  @override String get dashTrackWeekLabel       => 'Titre #1 (semaine)';
  @override String get dashUniqueArtistsLabel   => 'Artistes uniques';
  @override String get dashUniqueTracksLabel    => 'Titres uniques';
  @override String get dashUniqueAlbumsLabel    => 'Albums uniques';
  @override String get dashThisWeekLabel        => 'Cette semaine';
  @override String get dashDayUnitShort         => 'j';
  @override String get setupEnableFavorites      => 'Activer les favoris (facultatif)';
  @override String get setupFavoritesExplain     => 'Votre clé secrète permet à l\'application d\'ajouter un titre à vos favoris, ou de l\'en retirer, directement sur votre compte Last.fm.';
  @override String get setupSecretKeyLabel       => 'Clé secrète Last.fm';
  @override String get favConnectInvalidSecret   => 'La clé secrète doit faire 32 caractères.';
  @override String get favConnectDialogTitle     => 'Autoriser les favoris';
  @override String get favConnectDialogBody      => 'Autorisez l\'application sur la page Last.fm ouverte dans votre navigateur, puis revenez ici et confirmez.';
  @override String get favConnectDialogConfirm   => 'J\'ai autorisé';
  @override String get favConnectSuccess         => 'Favoris activés avec succès !';
  @override String get favConnectError           => 'Impossible d\'activer les favoris. Vérifiez que votre clé secrète est correcte et que vous avez autorisé LastStats sur Last.fm, puis réessayez.';
  @override String get acctApiKeysSection        => 'Clés API';
  @override String get acctSecretKeyLabel        => 'Clé secrète';
  @override String get acctSecretKeyNotSet       => 'Non renseignée';
  @override String get acctFavoritesExplain      => 'La clé secrète permet de mettre en favori (ou retirer) des titres directement sur Last.fm.';
  @override String get acctConnectFavorites      => 'Activer les favoris';
  @override String get acctDisconnectFavorites   => 'Désactiver les favoris';
  @override String get settingsFavoritesSection    => 'Favoris';
  @override String get settingsFavoritesSectionSub => 'Affiche le nombre de favoris dans les statistiques';
  @override String get settingsFavoritesNeedsKey   => 'Ajoutez votre clé secrète dans Compte pour activer';
  @override String get favSectionTitle           => 'Favoris';
  @override String get commonSeeMore             => 'Voir plus';
  @override String get favPageTitle              => 'Mes favoris';
  @override String get favSearchHint             => 'Rechercher un titre ou un artiste';
  @override String get favEmpty                  => 'Aucun favori pour le moment. Touchez le cœur d\'un titre pour l\'ajouter.';
  @override String get settingsLovedBadgeTitle => 'Badge cœur discret';
  @override String get settingsLovedBadgeSub   => 'Affiche un petit cœur sur les titres favoris dans les écoutes récentes, l\'historique et la recherche';
  @override String get favSortRecent   => 'Récents';
  @override String get favSortOldest   => 'Anciens';
  @override String get favSortArtistAz => 'Artiste A-Z';
  @override String get favSortTitleAz  => 'Titre A-Z';
  @override String get favFolderSortCustom => 'Manuel';
  @override String get favFoldersAll => 'Tous';
  @override String get favFolderNew => 'Nouveau dossier';
  @override String get favFolderNamePlaceholder => 'Nom du dossier';
  @override String get favFolderCustomEmojiTitle => 'Choisissez un emoji';
  @override String get favFolderCustomEmojiHelper => 'Un seul emoji, pas de texte.';
  @override String get favFolderDescPlaceholder => 'Description (optionnel)';
  @override String get favFolderRecentlyPlayed => 'Écoutés récemment';
  @override String get favFolderCreate => 'Créer';
  @override String get favFolderEdit => 'Modifier le dossier';
  @override String get favFolderDelete => 'Supprimer';
  @override String get favFolderDeleteConfirm => 'Supprimer ce dossier ? Les titres n\'y seront plus rangés.';
  @override String get favFolderAssignTitle => 'Ranger dans un dossier';
  @override String get favFolderEmoji => 'Emoji';
  @override String get favFolderColor => 'Couleur';
  @override String get favFolderSave => 'Enregistrer';
  @override String get favFolderEmpty => 'Ce dossier est vide. Appuyez longuement sur le cœur d\'un titre pour l\'ajouter ici.';
  @override String get rankingsWholeYear       => 'Toute l\'année';
  @override String get chartsExportGeneratedOn => 'généré le';
  @override String get faqQ1 => 'LastStats scrobble-t-il ma musique ?';
  @override String get faqA1 => DataSource.lb ? 'Non. LastStats se contente d’afficher les scrobbles déjà enregistrés sur votre compte ListenBrainz, elle n’en enregistre aucun elle-même.\n\nPour scrobbler automatiquement votre musique, il vous faut une appli dédiée comme Pano Scrobbler (sur Android).' : 'Non. LastStats se contente d’afficher les scrobbles déjà enregistrés sur votre compte Last.fm, elle n’en enregistre aucun elle-même.\n\nPour scrobbler automatiquement votre musique, il vous faut une appli dédiée comme Pano Scrobbler (sur Android).';
  @override String get faqQ3 => 'L’application fonctionne-t-elle sur macOS ou d’autres plateformes ?';
  @override String get faqA3 => 'LastStats est développée et testée sur Android. Le fonctionnement sur les autres plateformes (macOS, Windows, Linux…) n’est pas garanti, des bugs ou comportements inattendus restent possibles.';
  @override String get faqQ4 => 'LastStats est-elle open source ?';
  @override String get faqA4 => 'Oui ! Le code source est en libre accès sur GitHub. C’est un projet indépendant, fait avec passion par SanoBld. Vous pouvez y contribuer, signaler un bug ou juste laisser une étoile ⭐.';
  @override String get faqQ5 => 'Où sont stockées mes données ?';
  @override String get faqA5 => DataSource.lb ? 'Uniquement sur votre appareil. LastStats n’a pas de serveur, vos scrobbles sont mis en cache en local pour aller plus vite, et vos identifiants ListenBrainz restent aussi sur votre appareil. Rien n’est envoyé ailleurs qu’à l’API officielle de ListenBrainz.' : 'Uniquement sur votre appareil. LastStats n’a pas de serveur, vos scrobbles sont mis en cache en local pour aller plus vite, et vos identifiants Last.fm restent aussi sur votre appareil. Rien n’est envoyé ailleurs qu’à l’API officielle de Last.fm.';
  @override String get faqQ6 => 'Comment activer les favoris ?';
  @override String get faqA6 => 'Avec Last.fm, allez dans Paramètres > Compte et renseignez votre clé secrète (elle se trouve à côté de votre clé API sur last.fm/api/accounts). Avec ListenBrainz, il n’y a rien de plus à ajouter : votre jeton suffit. Une fois connecté, vous pouvez ajouter des titres en favori directement depuis l’application.';
  @override String get faqQ7 => 'C\'est quoi un \u00abscrobble\u00bb ?';
  @override String get faqA7 => DataSource.lb ? 'Un scrobble, c\'est un titre enregistr\u00e9 comme \u00e9cout\u00e9 sur votre compte ListenBrainz, c\'est le terme officiel de ListenBrainz pour \u00abune \u00e9coute compt\u00e9e\u00bb. Tous vos totaux (top artistes, statistiques, etc.) sont bas\u00e9s dessus.' : 'Un scrobble, c\'est un titre enregistr\u00e9 comme \u00e9cout\u00e9 sur votre compte Last.fm, c\'est le terme officiel de Last.fm pour \u00abune \u00e9coute compt\u00e9e\u00bb. Tous vos totaux (top artistes, statistiques, etc.) sont bas\u00e9s dessus.';
  @override String get faqQ8 => 'Comment fonctionnent les niveaux et les succ\u00e8s ?';
  @override String get faqA8 => 'Votre niveau de compte augmente avec votre nombre total de scrobbles, il n\'y a pas de maximum. Les cartes affichent aussi une bordure (du bronze \u00e0 l\'iridescent) selon le nombre d\'\u00e9coutes de l\'artiste, du titre ou de l\'album concern\u00e9. Tout est calcul\u00e9 automatiquement \u00e0 partir de vos statistiques d\u00e9j\u00e0 en cache, sans requ\u00eate suppl\u00e9mentaire.';
  @override String get faqQ9 => 'Comment fonctionne le mode économie d\'énergie ?';
  @override String get faqA9 => 'Le mode économie d\'énergie réduit l\'activité de l\'app pour préserver la batterie : l\'effet de parallaxe au mouvement est désactivé, la fréquence d\'affichage est limitée à environ 60 Hz, les mises à jour en arrière-plan sont moins fréquentes, et les pochettes animées ainsi que les reflets des badges sont mis en pause. Les images, les exports et les cartes de partage gardent leur pleine qualité.\n\nVous pouvez l\'activer en permanence, le faire suivre l\'économiseur de batterie de votre téléphone, ou le déclencher sous un niveau de batterie de votre choix. Vous le trouverez dans Paramètres > Mode économie d\'énergie.';
  @override String get faqQ10 => 'Comment sauvegarder ou restaurer mes données ?';
  @override String get faqA10 => 'Allez dans Paramètres > Sauvegarde. Vous pouvez exporter un fichier de sauvegarde (avec ou sans votre clé Last.fm ou votre jeton ListenBrainz) puis le réimporter plus tard ou sur un autre appareil.';
  @override String get faqQ11 => 'L\'application fonctionne-t-elle hors ligne ?';
  @override String get faqA11 => 'Oui, dans une certaine mesure. Les statistiques déjà chargées restent consultables sans connexion grâce au cache local, mais une connexion reste nécessaire pour récupérer de nouveaux scrobbles.';
  @override String get faqQ12 => 'Puis-je changer de compte ou de service ?';
  @override String get faqA12 => 'Oui. Depuis Paramètres > Compte, déconnectez-vous puis reconnectez-vous avec un autre nom d’utilisateur, ou choisissez l’autre service (Last.fm ou ListenBrainz) sur l’écran de connexion. Le cache local est réinitialisé automatiquement pour éviter tout mélange de données.';
  @override String get faqQ13 => 'Comment configurer les notifications ?';
  @override String get faqA13 => 'Depuis Paramètres > Notifications, vous pouvez activer une alerte à la fin de chaque synchronisation, choisir la fréquence des alertes, ou désactiver complètement les notifications si vous préférez.';
  @override String get faqQ14 => 'Les images manquent ou chargent sans fin. Que faire ?';
  @override String get faqA14 => 'Videz le cache dans l’application (Paramètres > Cache), puis dans Android (Paramètres > Applications > LastStats > Stockage > Vider le cache). Si les images manquent toujours, sauvegardez vos données (Paramètres > Sauvegarde), désinstallez puis réinstallez l’application, et restaurez la sauvegarde.';
  @override String get settingsPlatformDisabledByShowAll => 'Choix désactivé : tous les liens sont déjà affichés.';
  @override String get commonInDevelopment => 'En développement';
  @override String get commonSeeLess => 'Voir moins';
  @override String get commonShare => 'Partager';
  @override String get newsCustomDate => 'Date personnalisée';
  @override String get aboutShortcuts => 'Raccourcis clavier';
  @override String get aboutShortcutsSub => 'Disponibles sur PC / grand écran';
  @override String get shortcutSwitchTabs => 'Changer d’onglet';
  @override String get shortcutSearch => 'Rechercher';
  @override String get shortcutClose => 'Fermer une fiche';
  @override String get shortcutRefresh => 'Actualiser';
  @override String get aboutDiscord => 'Rejoindre le Discord';
  @override String get aboutDiscordSub => 'Échange, suggestions et annonces en direct';
  @override String get achvTitle => 'Succès';
  @override String achvUnlocked(int unlocked, int total) => '$unlocked / $total débloqués';
  @override String get achvCatListening => 'Écoute';
  @override String get achvCatArtists => 'Artistes';
  @override String get achvCatAlbums => 'Albums';
  @override String get achvCatLoyalty => 'Fidélité';
  @override String get achvDescListening => 'Total de titres écoutés (scrobbles), tous artistes confondus.';
  @override String get achvDescArtists => "Nombre d'artistes différents écoutés au moins une fois.";
  @override String get achvDescAlbums => "Nombre d'albums différents écoutés au moins une fois.";
  @override String get achvDescLoyalty => DataSource.lb ? 'Ancienneté du compte ListenBrainz.' : 'Ancienneté du compte Last.fm.';
  @override String get achvCatTracks => 'Titres';
  @override String get achvDescTracks => 'Nombre de titres différents (distincts) écoutés.';
  @override String get achvCatPace => 'Rythme';
  @override String get achvDescPace => "Moyenne d'écoutes par semaine.";
  @override String get achvCatStreak => 'Assiduité';
  @override String get achvDescStreak => "Plus longue série de jours d'affilée avec au moins une écoute.";
  @override String get achvCatMarathon => 'Marathon';
  @override String get achvDescMarathon => "Le plus grand nombre d'écoutes en une seule journée.";
  @override String get achvCatSocial => 'Social';
  @override String get achvDescSocial => "Le nombre d'amis ou de profils ajoutés.";
  @override String get achvCatComparisons => 'Comparaisons';
  @override String get achvDescComparisons => 'Le nombre de comparaisons de goûts musicaux effectuées.';
  @override String get achvUnlockedBadge => 'Débloqué';
  @override String get achvLockedBadge => 'Verrouillé';
  @override String get dashRecap => 'Récap';
  @override String get recapDay => 'Aujourd\'hui';
  @override String get recapWeek => 'Cette semaine';
  @override String get recapMonth => 'Ce mois-ci';
  @override String get recapScrobbles => 'écoutes';
  @override String get recapArtists => 'Artistes';
  @override String get recapTracks => 'Titres';
  @override String get recapTopArtist => 'Artiste';
  @override String get recapTopTrack => 'Titre';
  @override String get recapTopAlbum => 'Album';
  @override String get recapAvgDay => 'Moy/jour';
  @override String get recapNoData => 'Aucune écoute pour cette période.';
  @override String get recapSeeFull => 'Voir le récap complet';
  @override String get recapTop10 => 'Top 10';

  // ── Discover filters ─────────────────────────────────────────────────────
  @override String get discoverSmartTitle => 'Filtre le plus utile en premier';
  @override String get discoverSmartSub => 'Selon l\'heure, le jour et ce que vous écoutez le plus';
  @override String get discoverForYou => 'Pour vous';
  @override String get discoverGlobalTrends => 'Tendances mondiales';
  @override String get discoverSrcForyou => 'Votre mix';
  @override String get discoverSrcOnthisday => 'Ce jour-là';
  @override String get discoverSrcFresh => 'Ce mois-ci';
  @override String get discoverSrcGenre => 'Vos genres';
  @override String get discoverSrcDeeper => 'Titres cachés';
  @override String get discoverSrcForgotten => 'Oubliés';
  @override String get discoverSrcAlbums => 'Albums';
  @override String get discoverSrcCountry => 'Votre pays';
  @override String get discoverTracks => 'Titres';
  @override String get discoverArtists => 'Artistes';
  @override String get discoverWeek => 'semaine';
  @override String get discoverMonth => 'mois';
  @override String get discoverYear => 'année';
  @override String get discoverNothing => 'Rien à afficher pour l\'instant';
  @override String discoverLike(String names) => 'Comme $names';
  @override String get dashReorderSections => 'Changer l\'ordre des sections';
  @override String get dashInfiniteTitle => 'Défilement infini';
  @override String get dashInfiniteSub => 'Découvrir tourne en boucle et propose toujours plus d\'idées';
  @override String get dashDiscoverTitle => 'Découvrir';
  @override String get dashDiscoverSub => 'Des idées de musique à faire défiler';
  @override String get dashSortButton => 'Trier';
  @override String get dashSortDone => 'Terminé';
  @override String get dashSortHint => 'Glissez pour changer l\'ordre';
  @override String get dashSortSmartNote => 'Le tri intelligent est activé, il peut donc changer cet ordre selon le moment.';
  @override String get dashSeparateRow => 'Sur sa propre ligne';
  @override String dashFiltersOf(String group) => 'Filtres de « $group »';
  @override String get apShapeSingle => 'Une seule forme';
  @override String get mvSource => 'Source vidéo';
  @override String get mvSrcAuto => 'Auto (Apple Music, puis YouTube)';
  @override String get mvSrcApple => 'Apple Music seulement';
  @override String get mvSrcYt => 'YouTube seulement (titres)';
  @override String get mvQualityT => 'Qualité vidéo';
  @override String get mvQAuto => 'Auto';
  @override String get mvQLow => 'Économie (360p)';
  @override String get mvTypesT => 'Afficher la vidéo pour';
  @override String get mvTracks => 'Titres';
  @override String get mvAlbums => 'Albums';
  @override String get mvArtists => 'Artistes';
  @override String get mvModeT => 'Mode';
  @override String get mvModeBest => 'Recommandé';
  @override String get mvModeSaver => 'Économie';
  @override String get mvModeMax => 'Qualité max';
  @override String get mvModeCustom => 'Personnalisé';
  @override String get mvSrcYtFirst => 'YouTube, puis Apple Music';

  // ── API tab ──
  @override String get apiTitle => 'API';
  @override String get apiCardSub => 'Services utilisés, quotas et consommation';
  @override String get apiSumToday => 'Requêtes aujourd\'hui';
  @override String get apiSumErrors => 'Erreurs';
  @override String get apiSumLimited => 'Limitées';
  @override String get apiIntro => 'Les compteurs ne concernent que cet appareil. Les fournisseurs appliquent leurs limites par adresse IP : les autres applications du même réseau comptent aussi. L\'app ralentit ou ignore automatiquement des requêtes pour rester dans ces limites.';
  @override String get apiCatListening => 'Données d\'écoute';
  @override String get apiCatMetadata => 'Métadonnées musicales';
  @override String get apiCatArtwork => 'Pochettes';
  @override String get apiCatLyrics => 'Paroles';
  @override String get apiCatTranslate => 'Traduction';
  @override String get apiCatUpdates => 'Mises à jour et actus';
  @override String get apiCatOther => 'Téléchargements d\'images';
  @override String get apiStatusIdle => 'Pas encore utilisée';
  @override String get apiStatusOk => 'OK';
  @override String get apiStatusNear => 'Proche de la limite';
  @override String get apiStatusPaused => 'En pause';
  @override String get apiProviderLimit => 'Limite du fournisseur';
  @override String get apiNoLimit => 'Aucune publiée';
  @override String get apiAppCeiling => 'Plafond de l\'app';
  @override String apiLimitPer(int n, String win) => '$n requêtes / $win';
  @override String get apiWinSecond => 'seconde';
  @override String get apiWinMinute => 'minute';
  @override String get apiWinHour => 'heure';
  @override String apiWinSeconds(int s) => '$s secondes';
  @override String get apiWindowUsage => 'Fenêtre en cours';
  @override String get apiRemaining => 'Restant';
  @override String apiResetsIn(String t) => 'Réinitialisation dans $t';
  @override String apiPausedFor(String t) => 'En pause pendant $t après une réponse de limite atteinte';
  @override String get apiToday => 'Aujourd\'hui';
  @override String get apiLastHour => 'Dernière heure';
  @override String get apiTotal => 'Total';
  @override String get apiRateLimited => 'Réponses de limite atteinte';
  @override String get apiSkipped => 'Ignorées par l\'app';
  @override String get apiLastCall => 'Dernier appel';
  @override String get apiNever => 'Jamais';
  @override String get apiNoKey => 'Aucune clé API requise';
  @override String get apiSharedKey => 'Clé de test publique partagée (offre gratuite)';
  @override String get apiUnofficial => 'Point d\'accès non officiel : aucun quota garanti, peut changer ou être bloqué sans préavis.';
  @override String get apiKeyInUse => 'Clé utilisée';
  @override String get apiOwnKey => 'Votre propre clé Last.fm';
  @override String apiBuiltinKey(int n, int total) => 'Clé intégrée $n sur $total';
  @override String get apiBackupOn => 'Clé de secours : activée';
  @override String get apiBackupOff => 'Clé de secours : désactivée';
  @override String get apiPerKey => 'Requêtes par clé (aujourd\'hui / total)';
  @override String get apiLastfmNote => 'Last.fm ne publie aucun chiffre : il renvoie l\'erreur 29 quand une IP envoie trop de requêtes, et ses conditions interdisent de contourner cette limite. Environ 5 requêtes par seconde par IP est la valeur habituelle ; l\'app reste sous 4.';
  @override String get apiStorageTitle => DataSource.lb ? 'Données ListenBrainz stockées' : 'Données Last.fm stockées';
  @override String apiStorageValue(String used, String cap) => '$used sur $cap autorisés';
  @override String get apiStorageOver => DataSource.lb ? 'Au-dessus de la limite de 100 Mo fixée par les conditions de l\'API ListenBrainz. Videz l\'historique des scrobbles dans Stockage pour être conforme.' : 'Au-dessus de la limite de 100 Mo fixée par les conditions de l\'API Last.fm. Videz l\'historique des scrobbles dans Stockage pour être conforme.';
  @override String get apiReset => 'Réinitialiser les compteurs';
  @override String get apiLimiter => 'Limiter les requêtes';
  @override String get apiLimiterSub => 'Ralentit les requêtes pour rester sous les quotas des API. Désactivé = plus rapide, sans attente.';
  @override String get apiResetBody => 'Tous les compteurs de requêtes seront remis à zéro.';
  @override String get apiResetDone => 'Compteurs réinitialisés';
}

// ══════════════════════════════════════════════════════════════════════════
//  Keyed strings (fr) — read through tx('key') / tx('key', {'n': '3'}).
//  Placeholders like {n} are replaced by tx(). Keys must exist in all 10
//  strings_xx.dart files (a missing one falls back to English, then French).
// ══════════════════════════════════════════════════════════════════════════
const Map<String, String> kTxFr = {
  'st_notif_on': 'Notifications activées',
  'st_notif_off': 'Notifications désactivées',
  'st_notif_count': '{n} types actifs',
  'st_notif_perm': 'Autorisation du système requise',
  'st_notif_none': 'Aucun type de notification choisi',
  'st_sync_on': 'Synchronisation automatique activée',
  'st_sync_off': 'Synchronisation automatique désactivée',
  'st_sync_on_s': 'Vos données se mettent à jour toutes seules.',
  'st_sync_off_s': 'Les données ne se mettent à jour que sur demande.',
  'st_bkp_on': 'Sauvegarde automatique activée',
  'st_bkp_off': 'Sauvegarde automatique désactivée',
  'st_bkp_on_s': 'Vos réglages sont sauvegardés automatiquement.',
  'st_bkp_off_s': 'Activez-la pour ne jamais perdre vos réglages.',
  'st_bkp_next': 'Prochaine sauvegarde : {d}',
  'cmp_breakdown': 'Ce qui vous rapproche',
  'cmp_by_artists': 'Artistes',
  'cmp_by_genres': 'Genres',
  'cmp_by_tracks': 'Titres',
  'cmp_by_albums': 'Albums',
  'eco_on': 'Économie d\'énergie activée',
  'eco_off': 'Économie d\'énergie désactivée',
  'eco_why_manual': 'Activée en permanence, par vos soins',
  'eco_why_system': 'L\'économiseur de batterie de votre appareil est activé',
  'eco_why_battery': 'La batterie est à {n} %',
  'eco_off_hint': 'Choisissez ci-dessous quand l\'activer',
  'eco_trig': 'Quand l\'activer',
  'eco_sys_t': 'Quand l\'économiseur de batterie de l\'appareil est activé',
  'eco_sys_s': 'Suit le mode économie d\'énergie natif de votre téléphone et se désactive avec lui.',
  'eco_sys_na': 'Indisponible sur cet appareil (aucun économiseur de batterie système détecté).',
  'eco_chg': 'Ce qui change',
  'eco_chg1': 'L\'effet de parallaxe au mouvement est désactivé',
  'eco_chg2': 'La fréquence de l\'écran est limitée à environ 60 Hz',
  'eco_chg3': 'Les mises à jour en arrière-plan sont moins fréquentes',
  'eco_chg4': 'Les pochettes animées et les reflets des badges sont en pause',
  'eco_chg_note': 'Tout le reste garde sa pleine qualité : images, exports et cartes de partage.',
  'lib_section': 'Bibliothèque',
  'lib_merge_t': 'Lier les versions d\'un même titre',
  'lib_merge_s': 'Remaster, single, (feat. …), édition deluxe : comptés comme un seul titre ou album, écoutes additionnées. Les remix, lives et instrumentaux restent séparés.',
  'lib_split_t': 'Séparer les collaborations',
  'lib_split_s': '« Gims & Damso » compte pour Gims et pour Damso au lieu d\'être un artiste à part. Les groupes comme « Simon & Garfunkel » restent entiers.',
  'lib_step_t': 'Votre bibliothèque',
  'lib_step_s': 'Choisissez comment l\'application regroupe vos écoutes. Vous pourrez modifier ce choix à tout moment dans les réglages.',
  'bk_dash_t': 'Tableau de bord et démarrage',
  'bk_dash_s': 'Sections, en-tête, cartes de stats, découverte, onglet de démarrage',
  'bk_notif_t': 'Notifications',
  'bk_notif_s': 'Récaps, jalons, actualités et pastilles',
  'bk_lib_t': 'Options de bibliothèque',
  'bk_lib_s': 'Lier les versions d\'un titre, séparer les collaborations',
  'bk_prof_t': 'Profils favoris',
  'bk_prof_s': 'Les profils Last.fm que vous avez mis en favori',
  'about_legal_t': 'Mentions légales',
  'about_legal_site_t': 'Mentions légales et confidentialité',
  'about_legal_site_s': 'Éditeur, données traitées, services tiers, vos droits',
  'about_licenses_t': 'Licences open source',
  'about_licenses_s': 'Flutter et tous les packages utilisés',
  'about_legal_editor': 'Publié par Sano Bld, développeur indépendant. Contactez-nous sur Discord ou via les issues GitHub.',
  'about_legal_privacy': 'Vos données restent sur votre appareil et nous n\'en gardons aucune copie. L\'app contacte directement les services listés ici, et chacun reçoit au minimum votre adresse IP et la requête (par exemple un nom d\'artiste). La caméra sert uniquement à scanner un QR code. Non destinée aux moins de 15 ans sans accord d\'un parent.',
  'about_legal_marks': 'LastStats est indépendante et n\'est ni affiliée ni approuvée par Last.fm, Spotify, YouTube, Apple, Deezer, TheAudioDB, MusicBrainz, Wikipedia ou GitHub. Les noms et logos appartiennent à leurs propriétaires, comme les pochettes et métadonnées. Les textes Wikipedia sont sous licence CC BY-SA.',
  'about_readme_t': 'README et activité du projet',
  'about_readme_s': 'Lire le README, derniers commits, workflows, version, téléchargements',
  'fold_show': 'Afficher ({n})',
  'fold_hide': 'Réduire',
  'readme_sub': 'Le projet et son activité',
  'readme_version': 'Version',
  'readme_downloads': 'Téléchargements',
  'readme_stars': 'Étoiles',
  'readme_license': 'Licence',
  'readme_commits': 'Derniers commits',
  'readme_workflows': 'Derniers workflows',
  'readme_retry': 'Réessayer',
  'readme_github': 'Ouvrir sur GitHub',
  'readme_failed': 'Impossible de charger (hors ligne ou limite GitHub atteinte).',
  'ago_min': 'il y a {n} min',
  'ago_h': 'il y a {n} h',
  'ago_d': 'il y a {n} j',
  'load_restored': '{n} scrobbles restaurés',
  'load_ready': 'Prêt à importer',
  'load_connecting': 'Connexion à Last.fm…',
  'load_done': 'Import terminé',
  'txt_sec': 'Texte',
  'txt_size': 'Taille du texte',
  'txt_font': 'Police',
  'txt_font_def': 'Par défaut (Android)',
  'font_import': 'Importer une police',
  'font_import_s': 'Fichier .ttf ou .otf (3 Mo max)',
  'font_remove': 'Supprimer la police importée',
  'font_bad': 'Cette police est inutilisable : le fichier est invalide ou dépasse 3 Mo',
  'qs_l8_t': 'Police',
  'art_popular': 'Populaires',
  'art_recent': 'Récents',
  'bio_src_wiki': 'Source : Wikipédia',
  'bio_src_wiki_orig': 'Texte original · Wikipédia',
  'dash_motion_t': 'Pochette animée sur l\'accueil',
  'dash_motion_s': 'Joue la vidéo du titre en cours sur la carte de lecture et dans l\'en-tête. Nécessite les pochettes vidéo.',
  'onb_cov_t': 'Pochettes, images et animations',
  'onb_cov_s': 'Choisissez la forme des images, l\'affichage des pochettes et le style des animations.',
  'onb_sync_t': 'Synchronisation et batterie',
  'onb_sync_s': 'Gardez vos statistiques à jour sans trop consommer la batterie de votre téléphone.',
  'onb_autosync_t': 'Synchronisation automatique',
  'onb_autosync_s': 'L\'application vérifie régulièrement, en arrière-plan, si vous avez de nouvelles écoutes.',
  'onb_freq': 'Fréquence de vérification',
  'onb_every_h': 'Toutes les {h} heures',
  'onb_every_1h': 'Toutes les heures',
  'load_backup_note': 'Sauvegarde détectée : seuls les scrobbles plus récents seront vérifiés.',
  'dash_nowplay': 'En cours d\'écoute',
  'dash_stats': 'Statistiques',
  'dash_recent': 'Écoutes récentes',
  'dash_discover': 'Découverte',
  'dash_friends': 'Amis',
  'dash_chart': 'Graphique du tableau de bord',
  'dash_calendar': 'Calendrier',
  'dash_monthly': 'Mensuel',
  'cache_video_t': 'Pochettes animées en mémoire',
  'cache_video_s': 'Mémoire vidéo utilisée : {mem} · {players} lecteur(s) actif(s) · {links} lien(s) en mémoire',
  'cache_video_short': 'Vidéos animées',
  'cache_video_cleared': 'Vidéos des pochettes animées libérées de la mémoire',
  'cache_memory_section': 'Mémoire',
  'cache_storage_section': 'Stockage',
  'lvl': 'Niveau {n}',
  'lvl_history': 'Historique des niveaux',
  'set_mblur_t': "Flou d'animation",
  'menu_copied': "Copié",
  'menu_select': "Sélectionner",
  'sel_count': "{n} sélectionné(s)",
  'sel_remove': "Retirer des favoris",
  'sel_cancel': "Annuler",
  'menu_add_folder': "Ajouter à un dossier",
  'menu_copy_title': "Copier le titre",
  'menu_copy_both': "Copier artiste – titre",
  'set_mblur_s': "Léger flou lors des transitions de page et des apparitions",
  'about_insp_podium': "Inspiration : flou doux sur les transitions d'arrivée / de départ",
  'about_insp_metrolist': "Inspiration : glissement + fondu entre les onglets (Material 3)",
  'about_insp_m3skill': "Règles de mouvement : courbes, ressorts, axe partagé",
  'ui_beta': "Bêta",
  'ui_nothing_red_sub': "Rouge #FF2020",
  'ui_nothing_yellow_sub': "+ Jaune #FFC700",
  'set_living_t': 'Pochettes animées',
  'set_living_s': 'Les images bougent doucement avec un léger effet de zoom et de profondeur.',
  'set_motion_t': 'Pochettes vidéo',
  'set_motion_s': 'Lance la pochette animée en vidéo lorsqu\'elle existe pour le morceau.',
  'set_achv_t': 'Succès et niveaux',
  'set_achv_s': 'Suivez vos objectifs, vos badges et le niveau de votre compte.',
  'cache_img_limit_t': 'Limite du cache photos',
  'cache_img_limit_s': 'Pochettes, photos d\'artistes et avatars. Les plus anciennes sont supprimées en premier.',
  'cache_vid_limit_t': 'Limite du cache vidéo',
  'cache_vid_limit_s': 'Pochettes animées conservées sur l\'appareil pour les relire hors ligne (Android).',
  'cache_video_off': 'Désactivé',
  'cache_vid_disk_t': 'Pochettes animées sur le disque',
  'cache_vid_disk_s': '{size} · Pochettes animées enregistrées',
  'ap_harmony_title': 'Style des couleurs',
  'ap_harmony_mono': 'Monochrome',
  'ap_harmony_mono_sub': 'Une seule teinte, en différentes intensités. Les surfaces neutres restent sobres',
  'ap_harmony_tinted': 'Teinté',
  'ap_harmony_tinted_sub': 'Une seule teinte, et même les neutres (fonds, bordures, textes) prennent une légère couleur. Aucun gris neutre',
  'ap_harmony_classic': 'Classique',
  'ap_harmony_classic_sub': 'Material You standard, avec plusieurs teintes complémentaires',
  'ap_harmony_vivid': 'Vif',
  'ap_harmony_vivid_sub': 'Une seule teinte, plus saturée et intense',
  'ap_harmony_soft': 'Doux',
  'ap_harmony_soft_sub': 'Une seule teinte, plus discrète, proche du gris',
  'gr_night1': 'Encore debout, {name} ?',
  'gr_night2': 'Une nuit en musique, {name}',
  'gr_night3': 'Les nuits sont belles en musique, {name}',
  'gr_morning1': 'Bonjour, {name}',
  'gr_morning2': 'Bien réveillé, {name} ?',
  'gr_morning3': 'Un bon début de journée, {name}',
  'gr_afternoon1': 'Bon après-midi, {name}',
  'gr_afternoon2': 'Content de vous revoir, {name}',
  'gr_afternoon3': 'Vous revoilà, {name}',
  'gr_evening1': 'Bonsoir, {name}',
  'gr_evening2': 'Belle soirée, {name}',
  'gr_evening3': 'Vous revoilà, {name}',
  'gr_weekend1': 'Bon week-end, {name}',
  'gr_weekend2': 'Profitez du week-end, {name}',
  'gr_playing1': 'En pleine écoute, {name}',
  'gr_playing2': 'Belle sélection, {name}',
  'gr_playing3': 'Le son est bon, {name}',
  'gr_heavy1': 'Toujours aussi mélomane, {name}',
  'gr_heavy2': 'Les scrobbles s\'enchaînent, {name}',
  'gr_birthday1': 'Joyeux anniversaire de compte, {name} !',
  'gr_birthday2': 'Déjà {years} an(s) ensemble, {name} !',
  'gr_catchup1': '{friend} vous rattrape, {name} !',
  'gr_catchup2': 'Attention, {friend} est juste derrière vous, {name}',
  'gr_christmas1': 'Joyeux Noël, {name} !',
  'gr_christmas2': 'Belle fête de Noël, {name}',
  'gr_newyear1': 'Bonne année, {name} !',
  'gr_newyear2': 'Une année pleine de musique, {name} !',
  'gr_easter1': 'Joyeuses Pâques, {name} !',
  'gr_easter2': 'Belle fête de Pâques, {name}',
  'gr_spring1': 'Le printemps est là, {name}',
  'gr_spring2': 'Une playlist de printemps, {name} ?',
  'gr_summer1': 'Un air d\'été, {name}',
  'gr_summer2': 'Profitez du soleil, {name}',
  'gr_autumn1': 'Une ambiance d\'automne, {name}',
  'gr_autumn2': 'Les feuilles tombent, la musique reste, {name}',
  'gr_winter1': 'Un hiver en musique, {name}',
  'gr_winter2': 'Au chaud avec de la musique, {name}',
  'hdr_pick_t': 'Choisir une image sur l\'appareil',
  'hdr_pick_s': 'Stockée dans l\'app, utilisée à la place du lien',
  'hdr_pick_set': 'Image de l\'appareil utilisée (remplace le lien)',
  'hdr_remove_t': 'Supprimer l\'image de l\'appareil',
  'hdr_too_big': 'Image trop lourde (4 Mo maximum)',
  'hdr_invalid': 'Image invalide',
  'cache_confirm_t': 'Vider ce cache ?',
  'cache_confirm_b': '{name} sera supprimé. Cette action est irréversible.',
  'cache_api_limit_t': 'Limite des données API',
  'cache_api_limit_s': 'Taille maximale des données API stockées. Les plus anciennes sont supprimées en premier.',
  'key_internal_use': 'Utiliser la clé interne de l\'application',
  'key_internal_help': 'Option de secours : cette clé est partagée entre les utilisateurs. Elle peut atteindre ses limites ou cesser de fonctionner, et certaines fonctions peuvent alors dysfonctionner. Préférez votre propre clé lorsque c\'est possible.',
  'key_internal_active': 'Clé interne de l\'application',
  'key_fallback_title': 'Clé interne en secours',
  'key_fallback_sub': 'Votre clé est utilisée en priorité. Si Last.fm la refuse, l\'application réessaie automatiquement avec la clé interne.',
  'key_use_own': 'Utiliser ma propre clé API',
  'key_change_title': 'Changer de clé API',
  'key_change_sub': 'Remplacez votre clé par une autre, ou passez à la clé interne de l\'application.',
  'key_change_sub_internal': 'Vous utilisez la clé partagée de l\'application. Ajoutez votre propre clé pour ne plus dépendre des limites des autres utilisateurs.',
  'key_change_intro': 'Saisissez une nouvelle clé API pour ce compte, ou revenez à la clé interne de l\'application. Votre nom d\'utilisateur et vos statistiques ne changent pas.',
  'key_change_intro_internal': 'Ce compte utilise actuellement la clé interne de l\'application. Collez ci-dessous votre propre clé API Last.fm pour la remplacer. Votre nom d\'utilisateur et vos statistiques ne changent pas.',
  'key_change_hint': 'Une clé API fait 32 caractères. Vous pouvez la créer ou la retrouver sur last.fm/api/accounts.',
  'key_change_invalid_len': 'Une clé API doit contenir exactement 32 caractères. Vérifiez que vous l\'avez copiée en entier.',
  'key_change_same': 'Ce compte utilise déjà cette clé. Saisissez-en une différente.',
  'key_change_check_failed': 'Last.fm n\'a pas accepté cette clé. Vérifiez qu\'elle est correcte et que vous êtes connecté à Internet, puis réessayez.',
  'key_change_favorites_warn': 'La connexion aux favoris sera retirée, car elle dépend de l\'ancienne clé. Vous pourrez la reconnecter ensuite avec votre clé secrète.',
  'key_change_apply': 'Appliquer',
  'key_change_success': 'La clé API a bien été mise à jour.',
  'key_internal_fav_note': 'Les favoris nécessitent votre propre clé API et votre clé secrète Last.fm. Ajoutez votre clé ci-dessus pour pouvoir les activer.',
  'faq_q15': 'Puis-je changer ma clé API après la connexion ?',
  'faq_a15': 'Oui. Allez dans Paramètres > Compte, puis touchez « Changer de clé API ». Vous pouvez remplacer votre clé par une autre, ou ajouter la vôtre si vous aviez choisi la clé interne au départ. Vos statistiques restent les mêmes, seule la connexion aux favoris doit être refaite.',
  'nothing_wip_badge': 'En cours d\'amélioration',
  'nothing_wip_msg': 'Le style Nothing OS est en cours d\'amélioration, il n\'est donc pas disponible pour le moment. Il pourra être activé dans une prochaine version.',
  'ui_play_preview': 'Écouter l\'extrait',
  'ntf_test_title': '🔔 Notification de test',
  'ntf_test_body': 'Les notifications LastStats fonctionnent !',
  'ui_not_enough_data_yet_sy': 'Pas encore assez de données — synchronisez votre historique complet dans les réglages.',
  'ui_level': 'Niveau {level}',
  'ui_fetching': 'Récupération de {currentYea}… ({yearIndex}/{totalYears})',
  'ui_which_chart': 'Quel graphique ?',
  'ui_which_period': 'Quelle période ?',
  'ui_all_time': 'Depuis toujours',
  'ui_exporting': 'Export en cours…',
  'ui_chart_not_available_fo': 'Ce graphique n\'est pas disponible pour la période sélectionnée',
  'ui_could_not_generate_the': 'Impossible de générer l\'image. Veuillez réessayer.',
  'ui_error': 'Une erreur est survenue',
  'ui_loading_history': 'Chargement de l\'historique{yearLabel}… {pct} %',
  'ui_charts_will_be_more_ac': 'Les graphiques seront plus précis une fois l\'historique chargé.',
  'ui_load_the_full_history_': 'Chargez l\'historique complet pour accéder à toutes les années.',
  'ui_load': 'Charger',
  'ui_based_on_scrobbles_all': 'Basé sur {v_hourlyCou} scrobbles (toutes les années)',
  'ui_all_available_years': 'Toutes les années disponibles',
  'ui_based_on_scrobbles_fro': 'Basé sur {v_hourlyCou} scrobbles de {v_selectedY}',
  'ui_based_on_recent_scrobb': 'Basé sur {v_hourlyCou} scrobbles récents',
  'ui_analysing_your_last_20': 'Analyse vos ~200 derniers scrobbles',
  'ui_all_time_loading': 'Depuis toujours (données {v_selectedY} en cours)',
  'ui_all_time_2': 'Depuis toujours',
  'ui_export_a_chart': 'Exporter un graphique',
  'ui_scrobble_progression': 'Progression des scrobbles',
  'ui_your_musical_genres': 'Vos genres musicaux',
  'ui_based_on_your_top_arti': 'Basé sur vos artistes les plus écoutés (depuis toujours)',
  'ui_listening_habits': 'Habitudes d\'écoute',
  'ui_album_distribution': 'Répartition par album',
  'ui_listening_calendar': 'Calendrier musical',
  'ui_daily_activity_to': 'Activité journalière — {first} à {last}',
  'ui_daily_activity_all_yea': 'Activité journalière — toutes les années',
  'ui_daily_activity': 'Activité journalière — {v_selectedY}',
  'ui_load_history_to_see': 'Chargez l\'historique pour voir {v_selectedY}',
  'ui_daily_activity_last_12': 'Activité journalière — 12 mois',
  'ui_all_years': 'toutes les années',
  'ui_listening_streaks': 'Séries d\'écoute',
  'ui_total': 'Total',
  'ui_avg_mo': 'Moy./mois',
  'ui_best_month': 'Meilleur mois',
  'ui_hourly_distribution': 'Répartition horaire',
  'ui_activity_by_day_of_wee': 'Activité par jour de la semaine',
  'ui_current_streak': 'Série actuelle',
  'ui_d': 'j',
  'ui_best_streak': 'Meilleure série',
  'ui_best_streak_started_on': 'Meilleure série commencée le {bestStart}',
  'ui_no_data_for_this_perio': 'Aucune donnée pour cette période',
  'ui_load_history_to_displa': 'Chargez l\'historique pour afficher {what}',
  'ui_less': 'Moins',
  'ui_more': 'Plus',
  'ui_scan_a_profile': 'Scanner un profil',
  'ui_lvl': 'Niv. {level}',
  'ui_qr_code': 'QR code ?',
  'ui_add_a_qr_code_to_the_s': 'Ajouter un QR code à l’image partagée, pour que la personne qui la voit puisse scanner votre profil ?',
  'ui_no_qr': 'Sans QR',
  'ui_to_the_app': 'Vers l’app',
  'ui_to_last_fm': 'Vers Last.fm',
  'ui_compare_music_taste': 'Comparer les goûts musicaux',
  'ui_syncing_full_library': 'Synchronisation de toute la bibliothèque…',
  'ui_see_more': 'Voir plus',
  'ui_no_achievements_unlock': 'Aucun succès débloqué pour l\'instant. Continuez à écouter pour obtenir le premier !',
  'ui_no_animated_cover_for_': 'Pas de pochette animée pour cet album',
  'ui_source': 'Source : {source}',
  'ui_view_on_last_fm': 'Voir sur Last.fm',
  'ui_original_text_last_fm_': 'Texte original : Last.fm — Traduction : Google Translate',
  'ui_source_last_fm': 'Source : Last.fm',
  'ui_dark': 'Sombre',
  'ui_light': 'Clair',
  'ui_system': 'Système',
  'ui_colored_widgets': 'Widgets colorés',
  'ui_tint_home_screen_widge': 'Teinte les widgets de l\'écran d\'accueil avec l\'accent',
  'ui_search_settings': 'Rechercher un réglage…',
  'ui_no_settings_found': 'Aucun réglage ne correspond à votre recherche',
  'ui_all': 'Toutes',
  'ui_battery_saver': 'Mode économie d\'énergie',
  'ui_save_battery_fewer_eff': 'Économiser la batterie, moins d\'effets',
  'ui_musical_soulmates': 'Âmes sœurs musicales',
  'ui_great_compatibility': 'Très belle compatibilité',
  'ui_some_common_ground': 'Quelques points communs',
  'ui_fairly_different_taste': 'Goûts plutôt différents',
  'ui_worlds_apart_musically': 'Univers musicaux opposés',
  'ui_this_is_your_own_profi': 'C\'est votre propre profil !',
  'ui_artists_from_your_hist': '{uniqueArti} artistes de votre historique · bibliothèque complète de {targetUser}',
  'ui_artists_from_your_hist_2': '{uniqueArti} artistes de votre historique · les 200 principaux de {targetUser}',
  'ui_full_library_api': 'Bibliothèque complète (API)',
  'ui_top_200_artists_tracks': 'Vos 200 artistes et titres les plus écoutés (API)',
  'ui_could_not_work_out_the': 'Impossible de calculer la compatibilité.',
  'ui_music_compatibility': 'Compatibilité musicale',
  'ui_analyzing_musical_tast': 'Analyse des goûts musicaux…',
  'ui_artist': '{v_totalArti} artiste{v_totalArti2}',
  'ui_track': '{v_totalTrac} titre{v_totalTrac2}',
  'ui_album': '{v_totalAlbu} album{v_totalAlbu2}',
  'ui_shared_tracks': 'Titres en commun',
  'ui_shared_artists': 'Artistes en commun',
  'ui_no_shared_artists_foun': 'Aucun artiste en commun trouvé.',
  'ui_shared_albums': 'Albums en commun',
  'ui_play_count_unavailable': 'Décompte d\'écoutes indisponible pour l\'un des deux.',
  'ui_you_listen_to_this_x_m': 'Vous écoutez ça {x}x plus que {theirUsern}.',
  'ui_listens_to_this_x_more': '{theirUsern} écoute ça {x}x plus que vous.',
  'ui_you_both_listen_to_thi': 'Vous l\'écoutez à peu près autant tous les deux.',
  'ui_plays': '{plays} écoutes',
  'ui_compatibility': 'compatibilité',
  'ui_you_both_love': 'VOUS ADOREZ TOUS LES DEUX',
  'ui_shared_top_artist': 'ARTISTE PRÉFÉRÉ EN COMMUN',
  'ui_achievements': 'Succès',
  'ui_qr_not_recognized_not_': 'QR non reconnu — pas un profil LastStats/Last.fm',
  'ui_scan_a_profile_s_qr_co': 'Scannez un QR code de profil',
  'ui_favorites': 'Favoris',
  'ui_advanced_youtube_music': 'Client YouTube Music avancé.',
  'ui_syncs_the_glyphs_of_no': 'Synchronise les Glyphs des téléphones Nothing à la musique.',
  'ui_sources': 'Sources',
  'ui_official_flutter_docs_': 'Doc officielle Flutter (widgets, thèmes, API).',
  'ui_official_material_3_gu': 'Guide officiel Material 3 pour développer avec Flutter.',
  'ui_flutter_api_reference_': 'Référence API Flutter pour le thème Material 3.',
  'ui_official_flutter_packa': 'Package Flutter officiel pour les layouts adaptatifs.',
  'ui_android_widgets': 'Widgets Android',
  'ui_applies_the_accent_col': 'Applique la couleur d\'accent au fond des widgets de l\'écran d\'accueil. Désactivé : blanc ou noir pur.',
  'ui_turns_off_tilt_paralla': 'Désactive la parallaxe au mouvement, plafonne le taux de rafraîchissement de l\'écran, et ralentit les mises à jour en arrière-plan — le reste garde sa pleine qualité (images, exports, cartes de partage).',
  'ui_always_on': 'Toujours activé',
  'ui_force_eco_mode_on_rega': 'Force le mode économie d\'énergie, quel que soit le niveau de batterie.',
  'ui_auto_activate': 'Activation automatique',
  'ui_turn_on_below_a_batter': 'Activer l\'économie d\'énergie quand la batterie est faible',
  'ui_switches_on_by_itself_': 'Le mode économie d\'énergie s\'active tout seul lorsque le niveau de batterie devient bas. Vous pourrez choisir le niveau exact plus tard dans les réglages.',
  'ui_threshold': 'Seuil',
  'ui_choose_the_tab_display': 'Choisissez l\'onglet affiché au lancement de l\'app.',
  'ui_the_selected_tab_will_': 'L\'onglet sélectionné apparaîtra au prochain démarrage de l\'app.',
  'ui_friends_sync': 'Synchronisation des amis',
  'ui_sync_frequency': 'Fréquence de synchronisation',
  'ui_daily': 'Chaque jour',
  'ui_resync_everyone': 'Tout resynchroniser',
  'ui_version_history': 'Historique des versions',
  'ui_could_not_load_release': 'Impossible de charger l\'historique des versions. Vérifiez votre connexion et réessayez.',
  'ui_installed_dev_build_un': 'Installée : build de dev (version inconnue)',
  'ui_installed': 'Installée : {displayVer}',
  'ui_search_a_version_or_ch': 'Rechercher une version ou un changelog…',
  'ui_official': 'Officiel',
  'ui_no_release_matches_you': 'Aucune version ne correspond à votre recherche.',
  'ui_latest': 'DERNIÈRE',
  'ui_installed_2': 'INSTALLÉE',
  'ui_no_description': 'Aucune description fournie pour cette version.',
  'ui_download': 'Télécharger',
  'ui_view_release': 'Voir la release',
  'ui_details': 'Détails',
  'ui_all_past_releases_chan': 'Toutes les anciennes versions, changelogs et téléchargements',
  'ui_please_fill_both_field': 'Remplissez les deux champs pour continuer.',
  'svc_title': 'Choisissez votre service',
  'svc_sub': 'LastStats lit vos écoutes depuis l\'un de ces deux services.',
  'svc_lfm_s': 'Votre historique Last.fm.',
  'svc_lfm_paid': 'Gratuit',
  'svc_lb_s': 'Gratuit et open source (MetaBrainz). Connexion simple avec votre jeton utilisateur.',
  'svc_free': 'Gratuit',
  'svc_back': 'Changer de service',
  'lb_title': 'Connexion ListenBrainz',
  'lb_steps': '1. Créez un compte ListenBrainz gratuit ou connectez-vous. 2. Ouvrez vos réglages ListenBrainz. 3. Copiez votre jeton utilisateur et collez-le ici.',
  'lb_token': 'Jeton utilisateur',
  'lb_create': 'Créer un compte ListenBrainz',
  'lb_get_token': 'Récupérer mon jeton',
  'lb_docs': 'Aide sur l\'API',
  'lb_connect': 'Se connecter',
  'lb_invalid': 'Jeton invalide. Vérifiez-le dans vos réglages ListenBrainz.',
  'lb_neterr': 'ListenBrainz est injoignable. Veuillez vérifier votre connexion Internet.',
  'lb_ok': 'ListenBrainz connecté ({name}).',
  'lb_empty': 'Collez votre jeton pour continuer.',
  'sw_title': 'Données locales trouvées',
  'sw_body': 'L\'app contient déjà {n} écoutes enregistrées localement. Que faire avec le nouveau service ?',
  'sw_transfer': 'Transférer',
  'sw_transfer_s': 'Envoie ces écoutes vers ListenBrainz et les garde dans l\'app.',
  'sw_merge': 'Fusionner',
  'sw_merge_s': 'Garde les anciennes données et ajoute celles du nouveau service. En cas de conflit, Last.fm passe en premier.',
  'sw_fresh': 'Repartir de zéro',
  'sw_fresh_s': 'Efface les données locales et recharge depuis le nouveau service.',
  'sw_ok': 'OK',
  'sw_sending': 'Envoi des écoutes… {done} / {total}',
  'sw_merging': 'Fusion en cours… {year}',
  'sw_fail': 'Le transfert a échoué. Vos données locales sont conservées.',
  'lfm_create': 'Créer un compte Last.fm',
  'conn_lb_desc': 'Vos écoutes sont lues depuis ListenBrainz, avec votre jeton utilisateur. Aucune requête n\'est envoyée à Last.fm.',
  'acct_lb_token': 'Jeton ListenBrainz',
  'acct_lb_info': 'Le jeton se trouve dans vos réglages ListenBrainz. Gardez-le secret : il donne accès à votre compte.',
  'acct_lb_profile': 'Profil ListenBrainz',
  'acct_lb_view': 'Voir sur ListenBrainz',
  'acct_switch': 'Changer de service',
  'acct_switch_s': 'Passer de Last.fm à ListenBrainz, ou inversement',
  'ui_api_key_must_be_32_cha': 'La clé API doit contenir exactement 32 caractères.',
  'ui_profile_not_found': 'Profil introuvable. Vérifiez le nom d\'utilisateur et réessayez.',
  'ui_chart_monthly': 'Barres mensuelles',
  'ui_chart_cumul': 'Progression',
  'ui_chart_genres': 'Genres musicaux',
  'ui_chart_habits': 'Habitudes d\'écoute',
  'ui_chart_artists': 'Répartition des artistes',
  'ui_chart_albums': 'Répartition des albums',
  'ui_chart_calendar': 'Calendrier musical',
  'ui_chart_streaks': 'Séries d\'écoute',
  'ui_band_night': 'Nuit',
  'ui_band_morning': 'Matin',
  'ui_band_afternoon': 'Après-midi',
  'ui_band_evening': 'Soir',
  'qs_t1_t': 'Mode OLED',
  'qs_t1_s': 'Fond noir pur, économise l\'énergie sur les écrans OLED',
  'qs_t2_t': 'Mode économie d\'énergie',
  'qs_t2_s': 'Moins d\'animations et de mises à jour en arrière-plan pour économiser la batterie',
  'qs_t3_t': 'Notifications actualités',
  'qs_t3_s': 'Alertes pour les nouveautés, correctifs et annonces',
  'qs_t4_t': 'Retour haptique',
  'qs_t4_s': 'Courtes vibrations quand vous touchez, sélectionnez ou faites glisser',
  'qs_t5_t': 'Succès',
  'qs_t5_s': 'Affiche les succès débloqués et votre niveau',
  'qs_l1_t': 'Couleur d\'accent',
  'qs_l2_t': 'Thème',
  'qs_l3_t': 'Langue',
  'qs_l4_t': 'Plateforme musicale',
  'qs_l5_t': 'Compte',
  'qs_l6_t': 'Synchronisation',
  'qs_l7_t': 'Cache',
  'img_src_lastfm': 'Source : Last.fm',
  'img_src_ytmusic': 'Source : YouTube Music',
  'img_src_itunes': 'Source : Apple Music',
  'img_src_deezer': 'Source : Deezer',
  'img_src_audiodb': 'Source : TheAudioDB',
  'img_src_musicbrainz': 'Source : MusicBrainz',
  'img_src_wikipedia': 'Source : Wikipédia',
  'ds_type_artist': 'Artiste',
  'ds_type_album': 'Album',
  'ds_type_track': 'Titre',
  'pf_1': '👤 Profil utilisateur',
  'pf_2': '🎤 Artistes les plus écoutés — Depuis toujours',
  'pf_3': '💿 Albums les plus écoutés — Depuis toujours',
  'pf_4': '🎵 Titres les plus écoutés — Depuis toujours',
  'pf_5': '⏱️ Écoutes récentes',
  'pf_6': '🗓️ Cette semaine',
  'pf_7': '📅 Ce mois-ci',
  'pf_8': '📅 3 derniers mois',
  'pf_9': '📅 6 derniers mois',
  'pf_10': '📅 12 derniers mois',
  'pf_11': '📊 Historique mensuel',
  'pf_12': '❤️ Titres aimés',
  'pf_13': '🗓️ Artistes les plus écoutés — Semaine',
  'pf_14': '🗓️ Albums & titres — Semaine',
  'ds_tier_next': '{n} / {next} pour le palier suivant',
  'ds_tier_max': 'Palier maximum atteint 🎉',
  'ds_tier_first': 'Écoutez ce titre pour débloquer un premier palier (dès {n} écoutes).',
  'sl_import': 'Import de vos données',
  'sl_done': 'Importé !',
  'sl_connect': 'Connexion à Last.fm…',
  'sec_chart': 'Graphique / calendrier',
  'stat_avg_day': 'Moy. / jour',
  'stat_avg_week': 'Moy. / semaine',
  'stat_days_active': 'Jours actifs',
  'stat_scrobbles_week': 'Scrobbles (semaine)',
  'accent_purple': 'Violet',
  'accent_blue': 'Bleu',
  'accent_green': 'Vert',
  'accent_red': 'Rouge',
  'accent_orange': 'Orange',
  'accent_pink': 'Rose',
  'accent_teal': 'Sarcelle',
  'accent_neutral': 'Neutre',
  'shape_title': 'Formes des images',
  'shape_covers': 'Pochettes, artistes et albums',
  'shape_mix': 'Mélange',
  'shape_square': 'Carré',
  'shape_circle': 'Cercle',
  'shape_pick_one': 'Ou choisissez une seule forme',
  'friend_listening': 'En écoute',
  'friend_offline': 'Hors ligne',
  'tier_none': 'Aucun palier',
  'src_title': 'Sources',
  'src_scrobbles_meta': 'Scrobbles et métadonnées',
  'src_artwork': 'Pochette',
  'src_audio_preview': 'Extrait audio',
  'src_video_artwork': 'Pochette animée',
  'tip_love': 'Ajouter aux favoris',
  'rail_expand': 'Agrandir la barre latérale',
  'rail_collapse': 'Réduire la barre latérale',
  'a11y_loading': 'Chargement',
  'bk_pick_folder': 'Choisir le dossier de sauvegarde auto',
  'bk_save_title': 'Enregistrer la sauvegarde LastStats',
  'bk_pick_file': 'Choisir un fichier de sauvegarde LastStats',
  'nch_milestone_d': 'Prévient quand vous atteignez un jalon de scrobbles',
  'nch_grand_d': 'Alertes spéciales pour les grands jalons (1K, 10K, 100K, 1M…)',
  'nch_recap_d': 'Résumés d’écoute quotidiens et hebdomadaires',
  'nch_update_d': 'Prévient quand une nouvelle version de LastStats est disponible',
  'nch_news_d': 'Nouveautés, correctifs et annonces concernant LastStats',
  'nch_sync_d': 'Progression de la synchronisation de tout votre historique',
  'ntf_grand_1000000': 'Un million de scrobbles. C’est légendaire. 🎸',
  'ntf_grand_500000': 'Un demi-million de scrobbles. Vous ne vous arrêtez jamais. 🎧',
  'ntf_grand_250000': '{n} scrobbles : la musique ne s’arrête jamais. 🎶',
  'ntf_grand_100000': '{n} scrobbles ! Vous êtes un vrai passionné de musique. 🔥',
  'ntf_grand_50000': '{n} scrobbles. Vraiment impressionnant. 🎵',
  'ntf_grand_25000': '{n} scrobbles et vous êtes toujours à fond !',
  'ntf_grand_10000': '{n} scrobbles : vous passez à cinq chiffres ! 🎉',
  'ntf_grand_5000': '{n} scrobbles, et ce n’est pas fini !',
  'ntf_grand_1000': 'Vos {n} premiers scrobbles. Le voyage commence. 🎵',
  'ntf_update_title': 'LastStats {v} disponible',
  'ntf_update_body': 'Une nouvelle version est prête à être téléchargée.',
  'ntf_milestone_title': '🎵 Jalon : {n} scrobbles',
  'ntf_milestone_body': 'Vous venez d’atteindre {n} scrobbles sur Last.fm 🎶',
  'ntf_daily_title': '📊 Récap du jour · {d}',
  'ntf_weekly_title': '📅 Récap de la semaine · {w}',
  'ntf_year_title': '👀 Votre récap {y} est prêt',
  'ntf_year_body': 'Découvrez votre année {y} en musique : artistes, titres, albums et bien plus.',
  'ntf_recap_body': '{n} scrobbles · Favori : {a}',
  'ntf_n_today': '{n} scrobbles aujourd’hui',
  'ntf_n_week': '{n} scrobbles cette semaine',
  'ntf_top_artist': 'Artiste n°1 : {a}',
  'ntf_update_avail': '🆕 Mise à jour disponible',
  'ntf_update_ready': 'LastStats {v} est prête — touchez pour voir.',
  'ntf_sync_title': '🔄 Synchronisation des scrobbles…',
  'ntf_sync_done': '✅ Scrobbles synchronisés',
  'ntf_sync_new': '{n} nouveau(x) scrobble(s) ajouté(s).',
  'ntf_grand_t': '{v} scrobbles !',
  'ntf_year': 'Année {y}',
  'ntf_week': 'Semaine {w}',
  'reorder': 'Réorganiser',
  'sp_login_t': 'Connexion à Spotify',
  'sp_login_hint': 'Connectez-vous avec votre e-mail et votre mot de passe Spotify. La fenêtre se ferme toute seule une fois la connexion réussie.',
  'sp_risk_note': 'Attention : cette fonction repose sur des appels non officiels de Spotify, pas sur une API officielle. Spotify peut la modifier ou la bloquer à tout moment, elle peut cesser de fonctionner, et son usage peut aller à l\'encontre des conditions d\'utilisation de Spotify, ce qui pourrait entraîner des restrictions sur votre compte Spotify. Utilisation à vos risques.',
  'sp_perf_note': 'Performance : la recherche des Canvas lance un lecteur web caché en arrière-plan et fait des requêtes réseau en plus. Cela peut consommer plus de batterie, de données et de mémoire, et ralentir un peu l\'app. Retirez Spotify de cette liste si vous le remarquez.',
  'sp_t': 'Spotify (Canvas)',
  'sp_on': 'Connecté',
  'sp_off': 'Non connecté',
  'sp_off_s': 'Vous êtes déconnecté de Spotify. Reconnectez-vous pour obtenir les pochettes animées Canvas.',
  'mv_ytdash_t': 'Aussi sur le dashboard',
  'mv_ytdash_s': 'Utiliser YouTube pour le canevas animé en fond du profil sur le dashboard (désactivé par défaut)',
  'yr_title': 'Récap de l\'année',
  'yr_loading': 'Votre récap arrive, ne bougez pas…',
  'yr_error': 'Aïe, impossible de charger vos scrobbles. Vérifiez votre connexion.',
  'yr_retry': 'Réessayer',
  'yr_empty': 'Aucun scrobble en {year}… une année sabbatique ?',
  'yr_intro_h': 'Votre année {year} en musique',
  'yr_scrobbles': 'scrobbles',
  'yr_total_intro': 'Cette année, vous avez écouté pas moins de :',
  'yr_hours': 'Soit environ {h} heures de musique. Vos oreilles méritent une médaille ! (estimation)',
  'yr_top_artist': 'Votre artiste chouchou',
  'yr_top_artists': 'Top artistes',
  'yr_top_tracks': 'Top titres',
  'yr_top_albums': 'Top albums',
  'yr_plays': '{n} écoutes',
  'yr_months_h': 'Votre année, mois par mois',
  'yr_months': 'Janv,Févr,Mars,Avr,Mai,Juin,Juil,Août,Sept,Oct,Nov,Déc',
  'yr_best_month': 'Votre mois le plus actif : {m}, avec {n} scrobbles. Ça chauffait !',
  'yr_best_day': 'Votre plus grosse journée : le {d}, avec {n} scrobbles. Les écouteurs ont dû chauffer !',
  'yr_when_h': 'Quand vous écoutez',
  'yr_p_night': 'Vous écoutez surtout la nuit : chouette de nuit confirmée',
  'yr_p_morning': 'Vous écoutez surtout le matin : café et playlist, le duo gagnant',
  'yr_p_day': 'Vous écoutez surtout en journée : la bande-son de vos journées',
  'yr_p_evening': 'Vous écoutez surtout en soirée : l\'ambiance, c\'est votre truc',
  'yr_peak': 'Votre pic d\'écoute se situe vers {h} h, et votre jour préféré est le {d}.',
  'yr_streak_h': 'Votre régularité de métronome',
  'yr_streak': 'jours',
  'yr_style': 'Personnaliser',
  'yr_flame_h': 'Votre titre en feu',
  'yr_flame_s': 'écoutes pendant votre série de {n} jours',
  'yr_day_h': 'Votre record sur un titre',
  'yr_day_s': 'en une seule journée, le {d}. Quelle passion !',
  'yr_active': 'Vous avez écouté de la musique {n} jours sur {t}. Les autres jours ? Un silence suspect…',
  'yr_disc_h': 'Découvertes',
  'yr_new': 'artistes découverts cette année. Curieux, vous !',
  'yr_unique': 'Au total, vous avez écouté {a} artistes et {t} titres différents. Quelle variété !',
  'yr_card_hours': 'heures d\'écoute (estimées)',
  'yr_card_streak': 'jours d\'affilée',
  'yr_friends_h': 'Vous contre vos amis',
  'yr_rank': 'Vous êtes n°{r} sur {n}',
  'yr_you': 'Vous',
  'yr_twin_h': 'Votre jumeau musical',
  'yr_twin_s': 'Vous avez {n} artistes préférés en commun. Les grands esprits se rencontrent !',
  'yr_top_track': 'Votre tube n°1',
  'yr_top_album': 'Votre album fétiche',
  'yr_line_h': 'Votre année, cumul après cumul',
  'yr_cal_h': 'Votre année en calendrier',
  'yr_share_h': 'Où vont vos écoutes',
  'yr_share_err': 'Oups, impossible de créer l\'image. Réessayez.',
  'yr_share_profile': 'Utiliser ma photo de profil en fond',
  'yr_months_full': 'janvier,février,mars,avril,mai,juin,juillet,août,septembre,octobre,novembre,décembre',
  'yr_months_gen': 'janvier,février,mars,avril,mai,juin,juillet,août,septembre,octobre,novembre,décembre',
  'yr_day_fmt': '{d} {m}',
  'yr_weekdays_full': 'lundi,mardi,mercredi,jeudi,vendredi,samedi,dimanche',
  'sp_need': 'Spotify demande une connexion : Profil > Page de connexion.',
  'conn_title': 'Connexions',
  'conn_btn_t': 'Page de connexion',
  'conn_btn_s': 'Last.fm, Spotify et clés API',
  'conn_sp_desc': 'Sert aux vidéos de couverture (Canvas). Un compte Spotify est nécessaire.',
  'conn_connect': 'Se connecter',
  'conn_disconnect': 'Se déconnecter',
  'conn_keys': 'Clés API',
  'conn_manage': 'Gérer le compte',
  'conn_test': 'Tester Spotify',
  'conn_testing': 'Test en cours…',
  'conn_q_note': 'Canvas Spotify : une seule qualité. Les réglages de qualité ne s\'appliquent qu\'à Apple Music et YouTube.',
  'conn_lfm_desc': 'Votre historique Last.fm est lu avec votre propre clé API.',
  'conn_lfm_web': 'Se connecter avec Last.fm',
  'lfm_login_t': 'Connexion à Last.fm',
  'lfm_login_hint': 'Connectez-vous sur le site Last.fm. L\'application détectera votre nom d\'utilisateur, puis fermera la fenêtre.',
  'lfm_web_sub': 'Aucune clé API n\'est nécessaire : l\'application utilise sa propre clé intégrée.',
  'lfm_manual_hint': 'Nom d\'utilisateur introuvable automatiquement. Saisissez-le ci-dessous une fois connecté.',
  'lfm_manual_label': 'Nom d\'utilisateur',
  'rec': 'recommandé',
  'not_rec': 'non recommandé',
  'sm_title': 'Méthode de connexion',
  'sm_key_t': 'Ma clé API',
  'sm_key_s': 'Vous disposez de votre propre limite d\'utilisation, et les favoris sont disponibles.',
  'sm_builtin_t': 'Clé intégrée',
  'sm_builtin_s': 'Seul votre nom d\'utilisateur est nécessaire. La limite d\'utilisation est partagée avec les autres utilisateurs.',
  'wl_title': 'Bienvenue',
  'wl_sub': 'Renseignez votre pseudo Last.fm et votre propre clé API.',
  'sr_from_recent': 'Depuis vos recherches récentes',
  'sr_recent': 'Recherches récentes',
  'sr_suggestions': 'Suggestions',
  'sr_recommended': 'Recommandé',
  'sr_best': 'Meilleurs résultats',
  'cx_best_month': 'Meilleur mois',
  'cx_active_days': 'Jours actifs',
  'cx_peak_hour': 'Heure de pointe',
  'cx_top_artist': 'Artiste n°1',
  'cx_top_artists': 'Artistes les plus écoutés',
  'cx_by_month': 'Par mois',
  'cx_cumulative': 'Cumulé',
  'cx_clock': 'Horloge d\'écoute',
  'cx_others': 'Autres',
  'cx_artist_distribution': 'Répartition par artiste',
  'cx_daypart': 'Moments de la journée',
  'cx_night': 'Nuit',
  'cx_morning': 'Matin',
  'cx_afternoon': 'Après-midi',
  'cx_evening': 'Soirée',
  'cx_intensity': 'Intensité des jours',
  'cx_days': 'jours',
  'cx_busiest': 'Jours les plus intenses',
  'cx_weekend': 'Semaine vs week-end',
  'up_title': 'Mise à jour',
  'up_downloading': 'Téléchargement en cours…',
  'up_perm_title': 'Autorisation requise',
  'up_perm_body': 'Autorisez l’installation depuis LastStats dans les réglages Android, puis revenez ici et touchez Réessayer.',
  'up_installing': 'Ouverture de l’installation…',
  'up_restart': 'LastStats va se fermer puis se relancer.',
  'up_failed': 'Téléchargement impossible',
  'up_failed_body': 'Ouvrez le lien dans le navigateur pour installer la mise à jour.',
  'up_retry': 'Réessayer',
  'up_browser': 'Ouvrir dans le navigateur',
  'up_close': 'Fermer',
  'up_saved': 'Enregistré dans Téléchargements',
  'up_background': 'Continuer en arrière-plan',
  'ntf_dl_section': 'Téléchargements',
  'ntf_dl_title': 'Notifications de téléchargement',
  'ntf_dl_sub': 'Barre de progression pendant les téléchargements, même en arrière-plan',
  'ntf_dl_ready': 'Téléchargement terminé',
  'ntf_dl_failed': 'Téléchargement échoué',
  'ntf_act_read': 'Marquer comme lu',
  'ui_widget_bg': 'Fond des widgets',
  'ui_widget_bg_d': 'Affiche : formes du thème ; Uni : noir ou blanc selon clair/sombre ; Aucun : transparent',
  'ui_widget_bg_poster': 'Affiche',
  'ui_widget_bg_plain': 'Uni',
  'ui_widget_bg_none': 'Aucun',
  'ntf_act_read_all': 'Tout marquer comme lu',
  'ntf_act_install': 'Installer',
  'ntf_dl_install_hint': 'Touchez pour installer la mise à jour',
  'up_open_downloads': 'Ouvrir Téléchargements',
  'ic_title': 'Icône de l’application',
  'ic_note': 'L’icône change quand vous quittez l’app, dans la liste des applications. Sur l’écran d’accueil, remettez l’app ou ajoutez un raccourci avec le bouton ci-dessous.',
  'ic_default': 'Classique',
  'ic_white': 'Clair',
  'ic_nothing_black': 'Nothing sombre',
  'ic_nothing_white': 'Nothing clair',
  'ic_blue': 'Bleu',
  'ic_red': 'Rouge',
  'ic_pin': 'Ajouter à l’écran d’accueil',
  'lbl_step1_t': 'Ouvrez la page de votre jeton',
  'lbl_step1_s': 'Connectez-vous à ListenBrainz, puis copiez le « Jeton utilisateur ».',
  'lbl_open': 'Ouvrir ListenBrainz',
  'lbl_step2_t': 'Collez le jeton',
  'lbl_paste': 'Coller',
  'lbl_detected': 'Jeton détecté dans le presse-papiers',
  'lbl_use': 'Utiliser',
  'lbl_format_ok': 'Format de jeton valide',
  'lbl_format_bad': 'Un jeton ressemble à xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx',
  'lbl_err_format': 'Ce n\'est pas un jeton. Ne saisissez pas votre nom d\'utilisateur : copiez le « Jeton utilisateur » dans les réglages ListenBrainz.',
  'lbl_err_invalid': 'ListenBrainz refuse ce jeton. Vérifiez qu\'il est complet ou copiez-en un nouveau.',
  'lbl_err_rate': 'ListenBrainz demande d\'attendre un instant. Réessayez dans quelques secondes.',
  'lbl_err_server': 'Le serveur ListenBrainz ne répond pas correctement. Réessayez dans un moment.',
  'lbl_err_net': 'Impossible de joindre ListenBrainz. Vérifiez votre connexion.',
  'lbl_err_after': 'Connexion validée, mais l\'ouverture a échoué : {e}',
  'lbl_options': 'Options',
  'lbl_why': 'Le jeton accélère la lecture de votre historique et permet d\'ajouter des titres aux favoris.',
  'lbl_connected': 'Connecté en tant que {u}',
  'svc_recommended': 'Recommandé',
  'lfm_seg_key': 'Ma clé',
  'lfm_seg_builtin': 'Clé intégrée',
  'lfm_seg_web': 'Site web',
  'acct_lb_change': 'Changer de jeton',
  'acct_lb_change_s': 'Collez un nouveau jeton ListenBrainz',
  'acct_lb_changed': 'Jeton mis à jour',
  'bk_keys_desc_lb': 'Choisissez les éléments de connexion ListenBrainz à restaurer depuis cette sauvegarde.',
  'lbl_restore_bad': 'Cette sauvegarde ne contient pas de connexion utilisable.',
  'lbl_restored': 'Sauvegarde restaurée',
  'lbl_step3_t': 'Connectez-vous',
  'lbl_api_lb': 'Utilise votre jeton ListenBrainz. Limite : 1 requête par seconde, gérée automatiquement.',
  'lbl_key_needed': 'Les clés publiques sont désactivées : ajoutez votre propre clé API Last.fm dans Réglages › Connexions.',
  'api_tab_sources': 'Sources',
  'api_tab_apis': 'Toutes les API',
  'api_meta_sec': 'Sources des métadonnées',
  'api_meta_lfm_note': "Le nombre d'auditeurs, d'écoutes, les tags et les bios viennent de Last.fm.",
  'lfm_both_t': 'Les deux services',
  'lfm_both_s': 'Lie Last.fm et ListenBrainz et fusionne ton historique',
  'lfm_both_step1': 'Compte Last.fm',
  'lfm_both_step1_s': "Entre ton nom d'utilisateur Last.fm.",
  'lfm_both_step2': 'Compte ListenBrainz',
  'lfm_both_next': 'Suivant',
  'lfm_both_step3': 'Service principal',
  'lfm_both_step3_s': "Ses données passent en premier. L'autre comble seulement les trous.",
  'lfm_merge_t': 'Fusionner les deux historiques',
  'lfm_merge_s': "Comble les trous du service principal avec l'autre",
  'lfm_merge_note': "Une même écoute vue par les deux services (à moins d'1 minute d'écart) n'est gardée qu'une fois. Les deux historiques sont téléchargés la première fois.",
  'lfm_lb_sec': 'Last.fm en secours (mode ListenBrainz)',
  'lfm_lb_img': 'Images Last.fm',
  'lfm_lb_img_s': 'Si aucune autre source n\'a d\'image, demander à Last.fm.',
  'lfm_lb_meta': 'Détails Last.fm',
  'lfm_lb_meta_s': 'Complète les infos manquantes : auditeurs, écoutes, tags, bio, artistes similaires.',
  'lfm_lb_charts': 'Classements et recherche Last.fm',
  'lfm_lb_charts_s': 'Utilisés seulement si ListenBrainz ne renvoie rien.',
  'lfm_lb_note': 'Les données ListenBrainz passent toujours en premier. Last.fm ne complète que ce qui manque, avec la clé intégrée. Votre historique d\'écoute n\'est jamais lu depuis Last.fm.',
  'lfm_lb_nokey': 'Cette version n\'a pas de clé Last.fm intégrée : Last.fm est inutilisable ici.',
  'lfm_lb_card': 'Utilisé uniquement en secours pour les images, les détails et les classements (voir les interrupteurs ci-dessus).',
  'lfm_key_missing_build': 'Cette version n\'a pas de clé Last.fm intégrée (le secret LS_KEYS était absent à la compilation). Mettez à jour vers une version plus récente.',
  'api_img_sec': 'Sources d\'images',
  'api_img_sub': 'Glissez pour trier. La première source activée qui trouve une image est utilisée.',
  'api_vid_sec': 'Sources vidéo',
  'api_img_clear': 'Vider le cache d\'images (appliquer le nouvel ordre)',
  'api_img_cleared': 'Cache d\'images vidé',
  'api_help': '« Requêtes aujourd\'hui » : nombre d\'appels envoyés aux services depuis minuit. « Erreurs » : appels échoués (service en panne, accès refusé ou pas de réseau). « Limitées » : réponses « trop de requêtes » d\'un service, qui est alors mis en pause quelques instants.',
  'err_bad_response': 'Le serveur a renvoyé une réponse invalide. Le service est peut-être indisponible ou en maintenance. Veuillez réessayer dans quelques instants.',
  'dash_offline_cache': 'Impossible de se connecter au serveur. Les données enregistrées sur cet appareil sont affichées.',
  'news_btn': 'Actualités',
  'news_btn_sub': 'Pannes, maintenance et annonces',
  'news_load_failed': 'Les actualités n\'ont pas pu être chargées. Veuillez vérifier votre connexion Internet et réessayer.',
  'news_retry': 'Réessayer',
  'faq_lfm_h': 'FAQ Last.fm',
  'faq_lb_h': 'FAQ ListenBrainz',
  'ap_cov_section': 'Pochettes et succès',
  'faq_lfm_q1': 'Comment obtenir une clé API Last.fm ?',
  'faq_lfm_a1': 'Connectez-vous à Last.fm, ouvrez last.fm/api/account/create, indiquez un nom d’application et une courte description (l’URL de rappel peut rester vide), puis copiez la « clé API » affichée sur last.fm/api/accounts. Saisissez-la dans LastStats avec votre nom d’utilisateur Last.fm. La clé vous appartient : LastStats n’a aucune clé partagée.',
  'faq_lfm_q4': 'Comment mes écoutes arrivent-elles sur Last.fm ?',
  'faq_lfm_a4': 'LastStats se contente d’afficher vos scrobbles, elle n’en enregistre aucun. Utilisez une application de scrobbling ou un lecteur compatible Last.fm (par exemple Pano Scrobbler sur Android), connecté à votre compte Last.fm.',
  'faq_lfm_q5': 'Pourquoi mes derniers scrobbles ne s’affichent-ils pas ?',
  'faq_lfm_a5': 'Vérifiez d’abord que votre scrobbler fonctionne : le titre doit apparaître sur votre profil last.fm. Tirez ensuite l’écran vers le bas pour actualiser LastStats. Last.fm limite le nombre de requêtes qu’une application peut envoyer, donc LastStats espace ses appels : un très gros historique peut mettre du temps à se synchroniser la première fois.',
  'faq_lb_q1': 'Où trouver mon jeton utilisateur ListenBrainz ?',
  'faq_lb_a1': 'Connectez-vous sur listenbrainz.org, ouvrez listenbrainz.org/settings/ et copiez le « User token ». Gardez-le secret : il vous identifie. Dans LastStats, saisissez votre nom d’utilisateur ListenBrainz (votre nom d’utilisateur MusicBrainz) et le jeton. Il reste uniquement sur votre appareil.',
  'faq_lb_q2': 'ListenBrainz est-il gratuit ?',
  'faq_lb_a2': 'Oui. ListenBrainz est un projet open source de la fondation à but non lucratif MetaBrainz, et son utilisation est gratuite. LastStats n’a besoin que de votre jeton utilisateur : il n’y a pas de clé API à créer. Vos écoutes sont des données publiques placées sous licence CC0.',
  'faq_lb_q3': 'Pourquoi mes statistiques sont-elles vides ou absentes ?',
  'faq_lb_a3': 'ListenBrainz calcule les statistiques sur ses propres serveurs : elles peuvent arriver en retard pour un nouveau compte, après un gros import ou quand le service est très sollicité. Dans ce cas, l’API répond simplement que rien n’est encore prêt. Vos écoutes apparaissent en premier, les statistiques suivent plus tard. Réessayez un peu plus tard.',
  'faq_lb_q4': 'Comment récupérer mon historique Last.fm sur ListenBrainz ?',
  'faq_lb_a4': 'Connectez-vous sur listenbrainz.org (un compte MusicBrainz est nécessaire) et ouvrez listenbrainz.org/import-data/ pour importer vos écoutes Last.fm. Quand beaucoup de personnes importent en même temps, cela peut prendre du temps. Au changement de service, LastStats propose aussi de transférer les scrobbles enregistrés sur votre appareil.',
  'faq_lb_q5': 'Comment envoyer mes écoutes sur ListenBrainz ?',
  'faq_lb_a5': 'LastStats se contente d’afficher vos écoutes. Pour les enregistrer, utilisez un lecteur ou une application de scrobbling compatible avec ListenBrainz, connectée avec votre jeton ; la liste des applications prises en charge se trouve sur listenbrainz.org. Rappel : vos écoutes sont publiques.',
  'yr_ctx_month': 'Titre le plus écouté ({m})',
  'yr_ctx_peak': 'Titre le plus écouté à ces heures',
  'yr_ctx_artist': 'Titre le plus écouté de {a}',
  'yr_ctx_disc': 'Titre le plus écouté parmi vos découvertes',
  'yr_bg_full': 'Image en plein écran',
  'yr_bg_band': 'Image en bandeau en haut',
  'yr_bg_none': 'Sans image',
  'yr_sum_cover': 'Image du top 1',
  'yr_sum_profile': 'Profil',
  'yr_sum_none': 'Aucune',
  'yr_open_h': '{year} : entre la musique et vous, ça a fait des étincelles',
  'yr_open_s': 'On rembobine ?',
  'yr_guess_tip': 'Faites votre pari',
  'yr_guess_ok': 'Dans le mille ! Vous connaissez vos oreilles.',
  'yr_guess_no': 'Raté ! Voici le vrai chiffre :',
  'yr_pack_title': 'Vos top artistes',
  'yr_pack_cards': 'Cartes à collectionner',
  'yr_pack_hint': 'Balayez vers le haut pour ouvrir',
  'yr_pack_sfx': '*scriiitch*',
  'yr_rar_1': 'Légendaire',
  'yr_rar_2': 'Épique',
  'yr_rar_3': 'Rare',
  'yr_myst_track': 'Vous reconnaissez cet air ?',
  'yr_myst_album': 'Vous reconnaissez cette pochette ?',
  'yr_myst_btn': 'Révéler',
  'yr_myst_np': 'Titre mystère…',
  'yr_link_h': 'Ce qui vous lie',
  'yr_link_s': 'Votre point commun : vous passez de **{a}** à **{b}** sans transition. Vous avez **{n}** artistes préférés en commun. Impressionnant.',
  'yr_link_s1': 'Votre point commun : **{a}**. Vous avez **{n}** artiste préféré en commun. C\'est un début !',
  'yr_total_t': 'L\'année a été riche en écoutes',
  'yr_total_s': 'Nous avons fait le calcul…',
  'yr_total_h': 'Vos écoutes en {year}',
  'yr_tier_1': 'Pas mal',
  'yr_tier_2': 'Impressionnant',
  'yr_tier_3': 'Remarquable',
  'yr_tier_4': 'Monumental',
  'yr_first_h': 'Votre premier titre de {year}',
  'yr_first_s': 'Le {d} à {t}',
  'yr_q_artists': 'Combien d\'artistes différents avez-vous écoutés en {year} ?',
  'yr_q_artists_r': 'artistes différents',
  'yr_pack_intro': 'Vos cinq préférés se cachent à l\'intérieur…',
  'yr_q_month': 'Quel a été votre mois le plus intense ?',
  'yr_q_month_r': 'Votre mois record. On regarde ça de plus près ?',
  'yr_st_t': 'Entre votre musique et vous, ça faisait des étincelles',
  'yr_st_s': 'Alors, quel est votre statut musical ?',
  'yr_st_h': 'Votre statut musical',
  'yr_st_tri': 'Triangle amoureux',
  'yr_st_tri_s': 'Impossible de choisir entre **{a}** et **{b}** : seulement **{n}** écoutes d\'écart.',
  'yr_st_soul': 'Âme sœur',
  'yr_st_soul_s': 'Rien que **{a}**, c\'est **{p} %** de vos écoutes. C\'est sérieux.',
  'yr_st_exp': 'Esprit explorateur',
  'yr_st_exp_s': 'Votre top 10 ne pèse que **{p} %** de vos écoutes : vous allez partout.',
  'yr_st_loyal': 'Fidèle au poste',
  'yr_st_loyal_s': 'Votre top 5 fait **{p} %** de vos écoutes. Vous savez ce que vous aimez.',
  'yr_twinq_t': 'Saviez-vous que vous aviez un jumeau ?',
  'yr_twinq_s': 'Musicalement, bien sûr.',
  'yr_card_plays': 'Écoutes',
  'yr_card_share': 'Part de l\'année',
  'yr_card_since': 'Depuis le',
  'yr_card_fav': 'Titre favori',
  'yr_card_tap': 'Touchez une carte pour la mettre en avant',
  'yr_sound_on': 'Activer les sons',
  'yr_sound_off': 'Couper les sons',
};
