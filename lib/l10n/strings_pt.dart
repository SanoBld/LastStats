// lib/l10n/strings_pt.dart
// ══════════════════════════════════════════════════════════════════════════
//  Portuguese
// ══════════════════════════════════════════════════════════════════════════

import '../services/data_source.dart';
import "app_strings.dart";

class AppStringsPt implements AppStrings {
  const AppStringsPt();

  @override String get period7day     => 'Semana';
  @override String get period1month   => 'Mês';
  @override String get period3month   => '3 meses';
  @override String get period6month   => '6 meses';
  @override String get period12month  => 'Ano';
  @override String get periodOverall  => 'Tudo';

  @override String get navDashboard => 'Painel';
  @override String get navSearch    => 'Buscar';
  @override String get navRankings  => 'Rankings';
  @override String get navCharts    => 'Gráficos';
  @override String get navHistory   => 'Histórico';
  @override String get navSettings  => 'Configurações';

  @override String get cacheTitle                  => 'Armazenamento';
  @override String get cacheUsage                  => 'Uso';
  @override String get cacheLimit                  => 'Limite de armazenamento';
  @override String get cacheLimitHint              => 'Ao atingir o limite, as imagens menos recentes são excluídas automaticamente.';
  @override String get cacheClearSection           => 'Limpar';
  @override String get cacheImages                 => 'Imagens';
  @override String get cacheImagesSubtitle         => 'Capas de artistas, álbuns e faixas';
  @override String get cacheApiData                => 'Dados da API';
  @override String get cacheApiDataSubtitle        => 'Top artistas, álbuns, faixas recentes…';
  @override String get cacheScrobbles              => 'Histórico de scrobbles';
  @override String get cacheScrobblesSubtitle      => DataSource.lb ? 'Todo o seu histórico de audição baixado do ListenBrainz' : 'Todo o seu histórico de audição baixado do Last.fm';
  @override String get cacheClearBtn               => 'Limpar';
  @override String get cacheConfirmScrobblesTitle  => 'Excluir o histórico?';
  @override String get cacheConfirmScrobblesBody   => 'Todo o histórico será excluído e baixado novamente no próximo início.';
  @override String get cacheConfirmAllTitle        => 'Limpar todo o cache?';
  @override String get cacheConfirmAllBody         => 'Imagens, dados da API e histórico serão excluídos.';
  @override String get cacheDelete                 => 'Excluir';

  @override String get commonArtists          => 'Artistas';
  @override String get commonAlbums           => 'Álbuns';
  @override String get commonTracks           => 'Faixas';
  @override String get commonNoResults        => 'Nenhum resultado';
  @override String get commonRetry            => 'Tentar novamente';
  @override String get commonCancel           => 'Cancelar';
  @override String get commonApply            => 'Aplicar';
  @override String get commonPlays            => 'reproduções';
  @override String get commonListeners        => 'ouvintes';
  @override String get commonNowPlayingBadge  => 'AO VIVO';
  @override String get commonNowPlayingLong   => 'Tocando agora';
  @override String get commonRecentTracks     => 'Faixas recentes';
  @override String get commonNoRecentTracks   => 'Nenhuma faixa recente';
  @override String get commonTopArtists       => 'Top Artistas';

  @override String get rankingsTitle     => 'Rankings';
  @override String get rankingsPodium    => 'Pódio';
  @override String get rankingsContinued => 'Restante do ranking';
  @override String get rankingsAllYears  => 'Todos os anos';

  @override String get chartsTitle              => 'Gráficos';
  @override String get chartsMonthly            => 'Scrobbles (12 meses)';
  @override String get chartsArtistDist         => 'Top artistas (distribuição)';
  @override String get chartsMainstreamTitle    => 'Mainstream vs Joias raras';
  @override String get chartsMainstreamSubtitle => 'Popularidade mundial dos seus artistas favoritos.';
  @override String get chartsCompute            => 'Calcular';
  @override String get chartsRecompute          => 'Recalcular';
  @override String get chartsGem                => 'Joia rara';
  @override String get chartsMainstream         => 'Mainstream';
  @override String globalListeners(String count) => '$count ouvintes no mundo';

  @override String get historyTitle           => 'Histórico';
  @override String get historySubtitle        => 'Suas escutas, dia a dia';
  @override String get historyToday           => 'Hoje';
  @override String get historySelectDate      => 'Selecionar uma data';
  @override String get historyChronological   => 'Cronológico';
  @override String get historyList            => 'Lista';
  @override String get historyStats           => 'Estatísticas';
  @override String get historyNoTracks        => 'Nenhuma escuta nesse dia';
  @override String historyScrobbles(int n)    => '$n scrobbles';
  @override String historyArtistsCount(int n) => '$n artistas';
  @override String historyAlbumsCount(int n)  => '$n álbuns';
  @override String get historyTopArtists      => 'Top artistas';
  @override String get historyTopAlbums       => 'Top álbuns';
  @override String get historyTopTracks       => 'Top faixas';
  @override String get historyHourTracks      => 'faixa';
  @override List<String> get months => const [
    '', 'jan', 'fev', 'mar', 'abr', 'mai', 'jun',
    'jul', 'ago', 'set', 'out', 'nov', 'dez',
  ];
  @override String dayLabel(DateTime d) {
    const dias  = ['segunda-feira','terça-feira','quarta-feira','quinta-feira','sexta-feira','sábado','domingo'];
    const meses = ['','janeiro','fevereiro','março','abril','maio','junho',
        'julho','agosto','setembro','outubro','novembro','dezembro'];
    return '${dias[d.weekday - 1]}, ${d.day} de ${meses[d.month]} de ${d.year}';
  }

  @override String get searchTitle        => 'Buscar';
  @override String get searchProfiles     => 'Perfis';
  @override String get searchHintBar      => 'Artista, álbum, faixa ou perfil…';
  @override String get searchHintProfiles => DataSource.lb ? 'Buscar um usuário do ListenBrainz' : 'Buscar um usuário do Last.fm';
  @override String get searchHintArtists  => 'Buscar um artista';
  @override String get searchHintAlbums   => 'Buscar um álbum';
  @override String get searchHintTracks   => 'Buscar uma música';
  @override String get searchTypePrompt   => 'Digite na barra acima';
  @override String get searchAll          => 'Tudo';
  @override String get searchFolders => 'Pastas';
  @override String get searchFoldersHint => 'Crie uma pasta para guardar músicas, álbuns ou artistas.';
  @override String memberSince(String date) => 'Desde $date';
  @override String get perDay             => 'por dia';
  @override String get activityDays       => 'dias ativos';

  @override String get dashStats           => 'Estatísticas';
  @override String get dashTopTracks       => 'Top Faixas';
  @override String get dashFriends         => 'Amigos';
  @override String get dashRefresh         => 'Atualizar';
  @override String get dashRefreshFriends  => 'Atualizar amigos';
  @override String get dashScrobbles       => 'scrobbles';
  @override String get dashScrobblesPerDay => 'por dia';
  @override String get dashDaysActive      => 'dias ativos';
  @override String get dashLastTrack       => 'Última tocada';
  @override String get dashArtist1         => 'Artista #1';
  @override String get dashAlbum1          => 'Álbum #1';
  @override String get dashTrack1          => 'Faixa #1';
  @override String get dashNoFriends       => 'Nenhum amigo encontrado';
  @override String get dashResetCache      => 'Redefinir cache';
  @override String get dashResetCacheConfirm => DataSource.lb ? 'Todos os dados de scrobbles em cache serão excluídos e baixados novamente do ListenBrainz.' : 'Todos os dados de scrobbles em cache serão excluídos e baixados novamente do Last.fm.';

  @override String get dashFriendsActivity => DataSource.lb ? 'Atividade dos seus amigos do ListenBrainz' : 'Atividade dos seus amigos do Last.fm';

  @override String get settingsTitle             => 'Configurações';
  @override String get settingsAppearance        => 'Aparência';
  @override String get settingsTheme             => 'Tema';
  @override String get settingsThemeAuto         => 'Automático';
  @override String get settingsThemeLight        => 'Claro';
  @override String get settingsThemeDark         => 'Escuro';
  @override String get settingsAccentColor       => 'Cor de destaque';
  @override String get settingsAccentAuto        => 'Automático';
  @override String get settingsCustomColor       => 'Personalizado';
  @override String get settingsCustomColorEdit   => 'Editar';
  @override String get settingsDynamicColor      => 'Cor dinâmica';
  @override String get settingsDayNightAccent          => 'Acento dia/noite';
  @override String get settingsDayNightAccentToggle    => 'Cores diferentes para dia/noite';
  @override String get settingsDayNightAccentToggleSub => 'Usa uma cor de acento diferente para o tema escuro.';
  @override String get settingsDayNightAccentDark      => 'Cor (tema escuro)';
  @override String get settingsDayNightUseHours        => 'Usar horários específicos';
  @override String get settingsDayNightUseHoursSub     => 'Muda de cor pelo horário em vez do tema ativo.';
  @override String get settingsDayNightDayStart        => 'O dia começa às';
  @override String get settingsDayNightNightStart      => 'A noite começa às';
  @override String get settingsMaterialYou       => 'Material You';
  @override String get settingsMaterialYouSub    => 'Usa as cores do papel de parede do Android (Android 12 ou superior)';
  @override String get settingsMusicColor        => 'Cor a partir da música';
  @override String get settingsMusicColorSub     => 'Usa como cor de destaque a capa da faixa que está tocando';
  @override String get settingsMusicColorNote    => 'A cor dominante da capa atual substitui o destaque.';
  @override String get settingsMusicColorLocked  => 'Desative o Material You primeiro';
  @override String get settingsStartupPage       => 'Página inicial';
  @override String get settingsStartupTab        => 'Aba ao abrir';
  @override String get settingsDashboardSection  => 'Painel';
  @override String get settingsHeaderImage       => 'Imagem de cabeçalho';
  @override String get settingsHeaderImageSub    => 'A capa escolhida aparece como fundo da tela inicial.';
  @override String get settingsHeaderSource      => 'Fonte';
  @override String get settingsHeaderPeriod      => 'Período';
  @override String get settingsHeaderAnimation   => 'Transição';
  @override String get settingsHeaderAnimationSub => 'Animação ao trocar de capa.';
  @override String get settingsHeaderBlur        => 'Desfoque';
  @override String get settingsHeaderBlurNone    => 'Nenhum';
  @override String get settingsHeaderCustomUrl   => 'URL da imagem';
  @override String get settingsHeaderCustomUrlHint => 'https://exemplo.com/imagem.jpg';
  @override String get settingsHeaderCustomUrlSub  => 'Cole a URL direta de uma imagem (jpg, png, webp…).';
  @override String get settingsHeaderApply       => 'Aplicar';
  @override String get settingsHeaderFallback    => 'Imagem padrão';
  @override String get settingsHeaderFallbackSub => 'Imagem exibida no cabeçalho quando nenhuma música está tocando.';
  @override String get settingsHeaderFallbackUrlLabel => 'URL da imagem padrão';
  @override String get settingsVisibleSections   => 'Seções visíveis';
  @override String get settingsNowPlayingSection => 'Tocando agora';
  @override String get settingsStatsSection      => 'Estatísticas';
  @override String get settingsTopArtistsSection => 'Top Artistas';
  @override String get settingsTopTracksSection  => 'Top Faixas';
  @override String get settingsFriendsSection    => 'Amigos';
  @override String get settingsFriendsSectionSub => DataSource.lb ? 'Atividade dos seus amigos do ListenBrainz' : 'Atividade dos seus amigos do Last.fm';
  @override String get settingsAccount           => 'Conta';
  @override String get settingsConnectedProfile  => DataSource.lb ? 'Perfil do ListenBrainz conectado' : 'Perfil do Last.fm conectado';
  @override String get settingsLogout            => 'Sair';
  @override String get settingsLogoutTitle       => 'Sair da conta?';
  @override String get settingsLogoutContent     => 'Suas credenciais serão excluídas.';
  @override String get settingsLogoutConfirm     => 'Sair';
  @override String get settingsBackup            => 'Backup e restauração';
  @override String get settingsExport            => 'Exportar configurações';
  @override String get settingsExportSub         => 'Copia suas configurações em JSON para a área de transferência, para guardar ou compartilhar';
  @override String get settingsImport            => 'Restaurar um backup';
  @override String get settingsImportSub         => 'Restaura suas configurações a partir de um JSON exportado antes';
  @override String get settingsBackupInfo        => 'Inclui: tema, cores, chave de API, usuário, cabeçalho, favoritos. Compatível entre versões.';
  @override String get settingsUpdates           => 'Atualizações';
  @override String get settingsAutoUpdate        => 'Verificação automática';
  @override String get settingsAutoUpdateSub     => 'Procura uma nova versão em segundo plano, uma vez por dia.';
  @override String get settingsCheckNow          => 'Verificar agora';
  @override String get settingsUpToDate          => 'Atualizado';
  @override String settingsUpdateAvailable(String v) => 'v$v disponível';
  @override String get settingsCheckFailed       => 'Não foi possível verificar atualizações. Verifique sua conexão com a internet e tente novamente.';
  @override String settingsUpdateBanner(String v) => 'Atualização v$v';
  @override String get settingsDownload          => 'Baixar';
  @override String get settingsViewRelease       => 'Ver';
  @override String get settingsAbout             => 'Sobre';
  @override String get settingsVersion           => 'Versão';
  @override String get settingsWebVersion        => 'Versão web';
  @override String get settingsWebVersionSub     => 'sanobld.github.io/LastStats';
  @override String get settingsSourceCode        => 'Código-fonte';
  @override String get settingsSourceCodeSub     => 'github.com/SanoBld/LastStats-App';
  @override String get settingsLanguage          => 'Idioma';
  @override String get settingsAboutProjectDesc  => 'LastStats é um projeto pessoal de código aberto. Pode conter bugs.';
  @override String get settingsAboutSupport      => 'Apoie o projeto';
  @override String get settingsAboutSupportSub   => '⭐ Deixe uma estrela no GitHub';
  @override String get settingsFaq               => 'Perguntas frequentes';

  @override String get headerNowPlaying  => 'Tocando agora';
  @override String get headerTopTrack    => 'Faixa #1';
  @override String get headerTopAlbum    => 'Álbum #1';
  @override String get headerTopArtist   => 'Artista #1';
  @override String get headerCustomImage => 'Imagem personalizada';
  @override String get headerThemeColor  => 'Cor do tema';
  @override String get headerAnimNone    => 'Nenhuma';
  @override String get headerAnimFade    => 'Fade';
  @override String get headerAnimSlide   => 'Deslizar';
  @override String get headerAnimZoom    => 'Zoom';
  @override String get headerPeriodWeek  => 'Semana';
  @override String get headerPeriodMonth => 'Mês';
  @override String get headerPeriodAllTime => 'Todo período';

  @override String get colorPickerTitle       => 'Cor personalizada';
  @override String get colorPickerHue         => 'Matiz';
  @override String get colorPickerSaturation  => 'Saturação';
  @override String get colorPickerBrightness  => 'Brilho';
  @override String get colorPickerQuickColors => 'Cores rápidas';
  @override String get colorPickerInvalid     => 'Formato inválido';
  @override String get colorCustomTooltip     => 'Personalizado';

  @override String get exportTitle      => 'Exportar configurações';
  @override String get exportFilename   => 'Nome do arquivo';
  @override String get exportJsonContent => 'Conteúdo JSON';
  @override String get exportInfo       => 'Copie este JSON, cole em um arquivo de texto e nomeie com .json';
  @override String get exportCopy       => 'Copiar JSON';
  @override String get exportCopied     => 'Copiado!';
  @override String get importTitle      => 'Restaurar um backup';
  @override String get importHintLabel  => 'Cole aqui seu backup do LastStats.';
  @override String get importEmpty      => 'Nada para importar: o campo está vazio. Cole o JSON que você exportou do LastStats.';
  @override String get importInvalidJson  => 'JSON inválido.';
  @override String get importUnknownFile  => 'Arquivo não reconhecido.';
  @override String get importInvalidFormat => 'Formato inválido.';
  @override String get importSuccess    => 'Configurações restauradas com sucesso ✓';
  @override String get importRestore    => 'Restaurar';

  @override String get setupImportJson      => 'Importar JSON';
  @override String get setupImportHintLabel => 'Cole o conteúdo do seu arquivo JSON abaixo.';
  @override String get setupImportNote      => '{ "username": "…", "api_key": "…" }';
  @override String get setupImportFormat    => '{ "username": "...", "api_key": "..." }';
  @override String get setupInvalidFields   => 'JSON inválido: faltam os campos "username" ou "api_key".';

  @override String get detailTracklist       => 'Faixas';
  @override String get detailAlbumLabel      => 'Álbum';
  @override String get detailDuration        => 'Duração';
  @override String get detailTopTracks       => 'Faixas populares';
  @override String get detailTopAlbums       => 'Álbuns populares';
  @override String get detailBioReadMore     => 'Ler mais';
  @override String get detailBioReadLess     => 'Ler menos';
  @override String get detailUserPlays       => 'suas reproduções';
  @override String get detailGlobalPlays       => 'reproduções totais';
  @override String get detailUserRank        => 'posição';
  @override String get detailUserRankNA      => 'N/D';
  @override String get detailGlobalListeners => 'ouvintes';
  @override String get detailPeriod          => 'Período';
  @override String get detailBiography       => 'Biografia';
  @override String get detailGlobalListenersLabel => 'Ouvintes';
  @override String get detailTranslate       => 'Traduzir';
  @override String get detailShowOriginal    => 'Ver original';
  @override String get detailLyrics          => 'Letra';
  @override String get detailLyricsNotFound  => 'Letra não disponível';
  @override String get detailCopyLyrics      => 'Copiar letra';
  @override String get detailLyricsCopied    => 'Letra copiada';

  @override String get detailShoutbox => 'Shoutbox do Last.fm';
  @override String get detailShoutboxReply => 'Responder';  @override String get dashPerWeek           => 'por semana';

  @override String get onboardSkip             => 'Pular';
  @override String get onboardNext             => 'Próximo';
  @override String get onboardFinish           => 'Concluir';
  @override String get onboardBack             => 'Voltar';
  @override String get onboardAppearanceTitle  => 'Personalize seu estilo';
  @override String get onboardAppearanceSub    => 'Escolha o tema claro ou escuro, a cor de destaque e as opções de exibição.';
  @override String get onboardNotifTitle       => 'Fique por dentro';
  @override String get onboardNotifSub         => 'Escolha quais notificações deseja receber e se o telefone deve vibrar.';
  @override String get onboardFavTitle         => 'Seus perfis favoritos';
  @override String get onboardFavSub           => DataSource.lb ? 'Adicione amigos do ListenBrainz para encontrar rapidamente os perfis deles no aplicativo.' : 'Adicione amigos do Last.fm para encontrar rapidamente os perfis deles no aplicativo.';
  @override String get onboardFavHint          => DataSource.lb ? 'Usuário do ListenBrainz' : 'Usuário do Last.fm';
  @override String get onboardFavAdd           => 'Adicionar';
  @override String get onboardFavEmpty         => 'Nenhum favorito ainda';
  @override String get onboardFavSearchHint    => DataSource.lb ? 'Buscar um perfil do ListenBrainz…' : 'Buscar um perfil do Last.fm…';
  @override String get onboardFavNoResults     => 'Nenhum perfil encontrado';
  @override String get onboardFavFriendsTitle  => DataSource.lb ? 'Seus amigos do ListenBrainz' : 'Seus amigos do Last.fm';
  @override String get onboardFavNoFriends     => 'Nenhum amigo encontrado nessa conta';
  @override String get onboardFavSelected      => 'Favoritos selecionados';
  @override String get onboardDashTitle        => 'Seu painel';
  @override String get onboardDashSub          => 'Escolha quais seções mostrar na tela inicial. Você poderá alterá-las depois nas configurações.';
  @override String get onboardStartupTitle     => 'Tela inicial';
  @override String get onboardStartupSub       => 'Escolha qual aba abre primeiro quando o aplicativo é iniciado.';
  @override String get onboardPlatformTitle    => 'Onde você ouve música?';
  @override String get onboardPlatformSub      => 'Informe onde você ouve música. O aplicativo mostrará apenas os links úteis nas páginas de músicas, artistas e álbuns.';
  @override String get platformLastfm          => 'Last.fm';
  @override String get platformSpotify         => 'Spotify';
  @override String get platformYtMusic         => 'YouTube Music';
  @override String get platformOther           => 'Outra / mostrar tudo';
  @override String get settingsMusicPlatform          => 'Plataforma musical';
  @override String get settingsMusicPlatformSub       => 'Mostra apenas os links do seu serviço de música nas páginas de artista, álbum e faixa';
  @override String get settingsShowAllPlatformLinks    => 'Sempre mostrar tudo';
  @override String get settingsShowAllPlatformLinksSub => DataSource.lb ? 'Ignora o filtro e mostra todos os links (ListenBrainz, Spotify, YT Music, Web)' : 'Ignora o filtro e mostra todos os links (Last.fm, Spotify, YT Music, Web)';
  @override String get onboardUpdatesTitle     => 'Atualizações';
  @override String get onboardUpdatesSub       => 'O aplicativo verifica automaticamente se há uma nova versão disponível.';
  @override String get onboardPreview             => 'Prévia';
  @override String get onboardPreviewButton       => 'Botão';
  @override String get onboardPreviewOutline      => 'Botão principal';
  @override String get onboardPreviewText         => 'Texto de exemplo';
  @override String get onboardPreviewBubble       => 'Bolha';
  @override String get onboardDisplay             => 'Tela';
  @override String get onboardOledTitle           => 'Preto OLED';
  @override String get onboardOledSub             => 'O fundo fica totalmente preto no modo escuro, o que economiza bateria em telas OLED.';
  @override String get onboardArtworkColorTitle   => 'Cor a partir da capa';
  @override String get onboardArtworkColorSub     => 'A cor de destaque do aplicativo se adapta automaticamente à capa da música que está tocando.';
  @override String get onboardNewsTitle           => 'Notificações de novidades';
  @override String get onboardNewsSub             => 'Você é avisado quando uma nova função é adicionada ou um problema é corrigido.';
  @override String get onboardNewsBadgeTitle      => 'Ponto de novidades';
  @override String get onboardNewsBadgeSub        => 'Um ponto aparece no sino da tela inicial quando há uma novidade para ler.';
  @override String get onboardHapticTitle         => 'Feedback tátil';
  @override String get onboardHapticSub           => 'O telefone vibra levemente quando você toca em botões e em elementos importantes.';
  @override String get onboardRecaps              => 'Resumos';
  @override String get onboardDailyRecapTitle     => 'Resumo diário';
  @override String get onboardDailyRecapSub       => 'Todos os dias, receba um resumo do que você ouviu.';
  @override String get onboardWeeklyRecapTitle    => 'Resumo semanal';
  @override String get onboardWeeklyRecapSub      => 'Toda semana, receba a lista dos seus artistas, álbuns e músicas mais ouvidos.';
  @override String get onboardMilestonesSection   => 'Marcos de scrobbles';
  @override String get onboardMilestonesTitle     => 'Marcos';
  @override String get onboardMilestonesSub       => 'Uma notificação parabeniza você quando o número de reproduções chega a um número redondo.';
  @override String get onboardGrandMilestonesTitle => 'Grandes marcos';
  @override String get onboardGrandMilestonesSub   => 'Uma comemoração especial aparece quando você atinge um número muito grande de reproduções.';
  @override String get onboardDynamicColorSub      => 'O aplicativo usa as cores do seu papel de parede. Esta opção está disponível a partir do Android 12.';
  @override String get onboardBetaTitle            => 'Atualizações beta';
  @override String get onboardBetaSub              => 'Receba as versões de teste antes de todo mundo. Elas podem conter erros.';

  @override String get notifDetailTitle            => 'Notificação';
  @override String get notifDetailOpenLink         => 'Abrir link';

  @override String get settingsCheckingUpdates     => 'Verificando atualizações…';
  @override String get settingsTapToDownload       => 'Toque para baixar';

  @override String get detailLookingForPreview     => 'Procurando uma prévia…';
  @override String get detailPreview30Sec          => 'Prévia · 30 seg';

  @override String get setupTagline                => DataSource.lb ? 'Suas estatísticas do ListenBrainz, reinventadas.' : 'Suas estatísticas do Last.fm, reinventadas.';
  @override String get setupAnalyseProfile         => 'Analisar um perfil';
  @override String get setupConnecting             => 'Conectando…';
  @override String get setupStartAnalysis          => 'Iniciar análise';
  @override String get setupOr                     => 'ou';
  @override String setupWelcome(String username)   => 'Bem-vindo, $username!';
  @override String get setupUsernameLabel          => 'Usuário do Last.fm';
  @override String get setupApiKeyLabel            => 'Chave de API do Last.fm';
  @override String get setupApiKeyHint             => 'Chave hexadecimal de 32 caracteres';
  @override String get setupApiKeyPrivacyNote      => 'Sua chave é salva apenas neste dispositivo e nunca é enviada a terceiros.';
  @override String get setupRememberMe             => 'Lembrar de mim';
  @override String get setupGetApiKey              => 'Obter uma chave de API grátis';
  @override String setupScrobblesToImport(String c) => '$c scrobbles para importar';
  @override String get setupWelcomeBanner          => 'Bem-vindo ao LastStats!';
  @override String get setupOneTimeImportNote      => 'Importação única, as próximas aberturas serão instantâneas.';

  @override String get dashTapToDownload           => 'Toque para baixar.';
  @override String dashUpdateTitle(String version, bool isBeta) =>
      '${isBeta ? "Beta" : "Nova"} atualização: v$version';
  @override String get dashWeekLabel               => 'ESTA SEMANA';
  @override String get dashMonthLabel              => 'ESTE MÊS';
  @override String get dashYearLabel               => 'ESTE ANO';
  @override String get dashTopArtistLabel          => 'Artista mais ouvido';
  @override String get dashTopTrackLabel           => 'Faixa mais ouvida';
  @override String get dashScrobblesLabel          => 'Scrobbles';
  @override String get newsTypeFeatures            => 'Novidades';
  @override String get newsTypeFixes               => 'Correções';
  @override String get newsTypeUpdates             => 'Atualizações';
  @override String get newsTypeAlerts              => 'Alertas';
  @override String get newsTypeInfo                => 'Info';
  @override String get newsWhatsNew                => 'Novidades';
  @override String newsItemsCount(int n)           => '$n ${n > 1 ? "itens" : "item"}';
  @override String get newsFilters                 => 'Filtros';
  @override String get newsAll                     => 'Tudo';
  @override String get newsAnyDate                 => 'Qualquer data';
  @override String get newsNoNewsYet               => 'Nenhuma novidade ainda';
  @override String get settingsNotifications        => 'Notificações';
  @override String get settingsCache                 => 'Cache';
  @override String get settingsCardAppearanceSub     => 'Tema, destaque, layout, Material You';
  @override String get settingsCardDashboardSub      => 'Imagem de cabeçalho, seções visíveis, cartões de estatísticas';
  @override String get settingsCardStartupSub        => 'Aba exibida ao abrir o app';
  @override String get settingsCardNotificationsSub  => 'Marcos, resumos diários e semanais';
  @override String get settingsSync                  => 'Sincronização';
  @override String get settingsCardSyncSub           => 'Sincronização automática em segundo plano';
  @override String get settingsCardAccountSub        => DataSource.lb ? 'Perfil do ListenBrainz conectado, sair' : 'Perfil do Last.fm conectado, sair';
  @override String get settingsCardCacheSub          => 'Histórico, imagens, dados da API';
  @override String get settingsCardBackupSub         => 'Exportar e restaurar suas configurações';
  @override String get settingsCardUpdatesSub        => 'Verificar novas versões';
  @override String get settingsCardAboutSub          => 'Versão, código-fonte, créditos';
  @override String get settingsCardFaqSub            => 'Scrobbling, plataformas, código aberto';
  @override String get settingsRestartNotice => 'Algumas configurações exigem reiniciar o app para ter efeito completo.';
  @override String get syncPageTitle           => 'Sincronização de scrobbles';
  @override String get syncAutoTitle           => 'Sincronização automática';
  @override String get syncAutoSubtitle        => 'Sincroniza seu histórico em segundo plano em intervalos regulares';
  @override String get syncFrequencyLabel      => 'Frequência';
  @override String syncFrequencyHours(int h)   => 'A cada ${h}h';
  @override String get syncFrequencyDaily      => 'Uma vez por dia';
  @override String get syncManualTitle         => 'Sincronização manual';
  @override String get syncNowButton           => 'Sincronizar agora';
  @override String get syncInProgress          => 'Sincronizando…';
  @override String get syncLastSyncLabel       => 'Última sincronização';
  @override String get syncNeverLabel          => 'Nunca';
  @override String get syncTotalScrobblesLabel => 'Scrobbles em cache';
  @override String syncNewScrobblesFound(int n) => n == 0 ? 'Nenhum scrobble novo' : '$n scrobble(s) novo(s) encontrado(s)';
  @override String get syncUpToDateMsg         => 'Histórico em dia: nenhum scrobble novo para baixar';
  @override String get syncNotifNote           => 'Uma notificação com progresso aparece durante uma sincronização completa.';
  @override String get pcModeLayout      => 'Layout';
  @override String get pcModeNavLayout   => 'Layout de navegação';
  @override String get pcModeAuto        => 'Automático';
  @override String get pcModeSideRail    => 'Barra lateral';
  @override String get pcModeBottomBar   => 'Barra inferior';
  @override String get pcModeHintAuto    => 'Barra lateral em telas largas (≥ 720 dp), barra inferior em telas estreitas.';
  @override String get pcModeHintOn      => 'Sempre usar a barra de navegação lateral, independente do tamanho da tela.';
  @override String get pcModeHintOff     => 'Sempre usar a barra de navegação inferior, independente do tamanho da tela.';
  @override String get aboutTagline               => DataSource.lb ? 'Seu companheiro de estatísticas do ListenBrainz' : 'Seu companheiro de estatísticas do Last.fm';
  @override String get aboutAppInfo                => 'Informações do app';
  @override String get aboutScrobbleDownloader     => 'Baixador de scrobbles';
  @override String get aboutScrobbleDownloaderSub  => 'Baixe todo o seu histórico de scrobbles e salve em um arquivo';
  @override String get aboutPoweredBy              => 'Com tecnologia de';
  @override String get aboutImageDisclaimer        => 'As imagens de artistas, álbuns e faixas são obtidas automaticamente dessas fontes e às vezes podem estar incorretas ou não corresponder ao conteúdo real.';
  @override String get aboutFooter                 => 'Feito com ❤️ · Sem afiliação com Last.fm';

  @override String updatesPublishedOn(String date) => 'Publicado em $date';
  @override String get updatesCurrentVersion       => 'Versão atual';
  @override String get updatesBetaTitle            => 'Atualizações beta';
  @override String get updatesBetaSub              => 'Tenha acesso antecipado às versões pré-lançadas';

  @override String get backupWhatsIncluded         => 'O que está incluído';
  @override String get backupDownloadFile          => 'Baixe um arquivo .json';
  @override String get backupChooseFile            => 'Escolher um arquivo de backup';
  @override String get backupFileSaved             => 'Backup salvo';
  @override String get backupFileSaveFailed        => 'Não foi possível salvar o arquivo de backup. Verifique se há espaço livre e se o app pode gravar na pasta e tente novamente.';
  @override String get setupRestoreBackup          => 'Restaurar um backup';
  @override String get setupRestoreBackupSub       => 'Recupere sua conta e suas configurações a partir de um arquivo de backup no formato .json.';
  @override String get backupRestoreKeysTitle => 'Restaurar chaves de API';
  @override String get backupRestoreKeysDesc => 'Escolha quais chaves do Last.fm restaurar a partir deste backup.';
  @override String get backupRestoreApiKeyLabel => 'Chave de API';
  @override String get backupRestoreSecretKeyLabel => 'Chave secreta';
  @override String get backupIncludeFoldersLabel => 'Incluir pastas';
  @override String get backupIncludeFoldersDesc => 'Inclui as suas pastas de músicas e o conteúdo delas.';
  @override String get backupIncludeKeysDesc => 'Incluir as chaves no arquivo exportado';

  @override String get backupIncludeThemesLabel => 'Exportar temas';
  @override String get backupIncludeThemesDesc => 'Permite compartilhar apenas a aparência (cores, estilo) com outra pessoa.';

  @override String get backupAutoTitle => 'Backup automático';
  @override String get backupAutoEnableLabel => 'Ativar backup automático';
  @override String get backupAutoEnableDesc => 'Salva um backup sozinho, no intervalo escolhido abaixo.';
  @override String get backupAutoFreqLabel => 'Frequência';
  @override String get backupAutoFreqDaily => 'Todos os dias';
  @override String get backupAutoFreqWeekly => 'Todas as semanas';
  @override String get backupAutoFreqMonthly => 'Todos os meses';
  @override String get backupAutoFreqYearly => 'Todos os anos';
  @override String get backupAutoFolderLabel => 'Pasta de backup';
  @override String get backupAutoFolderDefault => 'Pasta padrão do aplicativo';
  @override String backupAutoNextLabel(String date) => 'Próximo backup: $date';  @override String get backupIncludeScrobblesLabel => 'Incluir todo o histórico';
  @override String get backupIncludeScrobblesDesc => 'Adiciona todas as músicas ouvidas desde o início (pode ser grande).';

  @override String get backupScrobblesSlowWarning => 'Isso pode demorar um pouco e é mais lento que um backup normal.';  @override String backupExportedOn(String date) => 'Backup de $date';
  @override String get backupScrobblesErrorTitle => 'Erro no histórico';
  @override String get backupScrobblesErrorDesc => 'Alguns anos do histórico parecem estar corrompidos neste arquivo. O que deseja fazer?';
  @override String get backupScrobblesKeepAnyway => 'Continuar mesmo assim';
  @override String get backupScrobblesCancel => 'Cancelar histórico';
  @override String get backupScrobblesSkipRefetch => 'Ignorar e baixar novamente online';  @override String get settingsCrashLog => 'Registro de erros';
  @override String get backupCrashLogDesc => 'Registra os erros encontrados pelo app, útil para reportar um bug.';
  @override String get backupCrashLogShare => 'Compartilhar registro';
  @override String get backupCrashLogClear => 'Limpar registro';
  @override String get backupCrashLogEmpty => 'Nenhum erro registrado';
  @override String get backupCrashLogCleared => 'Registro limpo';
  @override String get backupCrashLogClearConfirm => 'Limpar o registro de erros?';

  @override String get faqSectionLabel             => 'Perguntas frequentes';
  @override String get backupOverwriteWarning => 'Restaurar um backup substituirá suas configurações atuais.';
  @override String get faqOpenSourceBadge => 'LastStats é um projeto gratuito e de código aberto feito com ❤️ por SanoBld.';
  @override String get cacheUnlimited     => 'Ilimitado';
  @override String get cacheTotalUsed     => 'Total usado';
  @override String get cacheScrobblesShort => 'Histórico';
  @override String get restartHintFeatures => 'Alguns recursos podem exigir reiniciar o app para ter efeito.';
  @override String get reorderCardsTitle   => 'Reordenar cartões';
  @override String get commonSave          => 'Salvar';
  @override String get dashFallbackWhenNoMusic   => 'Quando nenhuma música está tocando';
  @override String get dashFallbackChooseDisplay => 'Escolha o que mostrar como fundo em vez disso';
  @override String get dashFallbackPeriodLabel   => 'Período do nº 1 exibido';
  @override String get fallbackPeriod1Week       => '1 semana';
  @override String get fallbackPeriod1Month      => '1 mês';
  @override String get fallbackPeriodAllTime     => 'Todo período';
  @override String get fallbackTypeNothing       => 'Nada';
  @override String get fallbackTypeTopTrack      => 'Faixa #1';
  @override String get fallbackTypeTopAlbum      => 'Álbum #1';
  @override String get fallbackTypeTopArtist     => 'Artista #1';
  @override String get fallbackTypeCustomImage   => 'Imagem personalizada';
  @override String fallbackWillShow(String detail) => 'Mostrará: $detail';
  @override String get fallbackWillShowCustomUrl => 'Mostrará: URL de imagem personalizada';

  @override String get dashAnimationBlurSection  => 'Animação e desfoque';
  @override String get dashMusicAnimationTitle   => 'Fundo animado de música';
  @override String get dashMusicAnimationSub     => 'Enquanto a música toca, a imagem do cabeçalho vira um fundo vivo: desfoque, cores que se movem e uma respiração suave.';
  @override String get dashMusicAnimationInfo    => 'O desfoque é automático neste modo (o controle não tem efeito). Se a capa em vídeo estiver ativa, ela toca por cima e o fundo pausa.';

  @override String get settingsTopAlbumsSection  => 'Top Álbuns';
  @override String get dashRecentPlaysLabel      => 'Reproduções recentes';
  @override String get dashStatCardsSectionLabel => 'Cartões de estatísticas';
  @override String get dashStatCardsHeading      => 'Cartões de stats';
  @override String get dashStatCardsSub          => 'Escolha e reordene os cartões mostrados no bloco de estatísticas.';
  @override String get settingsDashboardChartSection => 'Gráfico do painel';
  @override String get dashChartCalendarLabel => 'Calendário de escuta';
  @override String get dashChartMonthlyLabel => 'Barras mensais';
  @override String get settingsDisplayNameSection => 'Nome personalizado';
  @override String get settingsDisplayNameLabel => 'Como devemos chamar você?';
  @override String get settingsDisplayNameHint => 'Ex. Noham — deixe vazio para usar o nome da conta';
  @override String get newsSearchHint => 'Pesquisar nas novidades…';
  @override String get aboutOpenSourceLibs => 'Bibliotecas de código aberto';
  @override String get aboutOpenSourceLibsSub => 'Todos os pacotes Flutter usados para criar o app.';
  @override String get aboutLicenseSection => 'Licença';
  @override String get aboutLicenseText => 'Este projeto é publicado sob a licença GNU GPL v3: fique à vontade para usar, modificar e redistribuir, desde que as obras derivadas continuem de código aberto com a mesma licença e citem meu nome.';
  @override String get aboutLicenseLink => 'Ver licença completa';
  @override String get languageAiNote => 'As traduções foram geradas por IA e podem conter imprecisões.';
  @override String get aboutAiDevNote => 'A IA também foi usada para desenvolver este app.';
  @override String get notifWorkManagerInfo => 'As notificações são executadas em segundo plano via WorkManager. O app não precisa estar aberto. É necessária conexão com a internet.';
  @override String get notifIntervalTitle       => 'A cada X scrobbles';
  @override String get notifIntervalSubtitle    => 'Receba um aviso a cada vez que somar um número definido de scrobbles';
  @override String get notifRecapsSection       => 'Resumos de escuta';
  @override String get notifDailyRecapSubtitle  => 'Total de scrobbles + artista favorito do dia';
  @override String get notifWeeklyRecapSubtitle => 'Total de scrobbles + artista favorito da semana';
  @override String get notifNewsSection         => 'Novidades';
  @override String get notifSyncSection         => 'Sincronização';
  @override String get notifSyncTitle           => 'Notificações de sincronização';
  @override String get notifSyncSubtitle        => 'Avisa quando uma sincronização do histórico termina';
  @override String get notifSyncDetailTitle     => 'Detalhe do progresso';
  @override String get notifSyncDetailSubtitle  => 'Mostrar o andamento (ano atual, contador) durante a sincronização';
  @override String get notifNewsSubtitle        => 'Receba avisos de novos recursos, correções e anúncios';
  @override String get notifBadgeOnDashboard    => 'Emblema no painel';
  @override String get notifBadgeSubtitle       => 'Mostra um ponto no sino de novidades quando há anúncios não lidos';
  @override String get notifTestLabel           => 'Teste';
  @override String get notifPermissionDisabledTitle => 'Notificações desativadas';
  @override String get notifPermissionDisabledBody  => 'Permita as notificações nas configurações do sistema para que o LastStats possa enviar resumos, marcos e novidades.';
  @override String get notifGrantPermission     => 'Conceder permissão';
  @override String get notifThresholdIntro      => 'Você receberá uma notificação especial em cada um destes marcos:';
  @override List<String> get notifThresholdMessages => const [
    'Seus primeiros 1.000 scrobbles. A jornada começa. 🎵',
    'Você chegou a cinco dígitos! 🎉',
    'Você é um verdadeiro viciado em música. 🔥',
    'Um milhão de scrobbles. Isso é lendário. 🎸',
  ];
  @override String get notifIntervalDescription => 'Você será avisado toda vez que atingir X novos scrobbles';
  @override String get notifCustomValueLabel    => 'Valor personalizado';
  @override String get notifTimeNotifyAt        => 'Notificar às';
  @override String get notifDayOfWeek           => 'Dia da semana';
  @override List<String> get weekdaysShort => const ['Seg', 'Ter', 'Qua', 'Qui', 'Sex', 'Sáb', 'Dom'];
  @override List<String> get weekdaysNarrow => const ['S', 'T', 'Q', 'Q', 'S', 'S', 'D'];
  @override String get weekAbbrev => 'S';
  @override String get notifSendTest            => 'Enviar uma notificação de teste';
  @override String get notifSentCheckBar        => 'Confira sua barra de notificações!';
  @override String get notifMakeSureWorks       => 'Verifique se as notificações funcionam bem no seu celular.';
  @override String get notifSentBang            => 'Enviado!';
  @override String get notifSendButton          => 'Enviar';
  @override String get apVisualStyle             => 'Estilo visual';
  @override String get apStyleDefault            => 'Padrão';
  @override String get apNothingAccentLabel      => 'Destaque';
  @override String get apNothingClassic          => 'Clássico';
  @override String get apRedOnlyDesc             => 'Somente vermelho';
  @override String get apNothingMixed            => 'Misto';
  @override String get apRedYellowDesc           => 'Vermelho + toques de amarelo';
  @override String get apNothingActiveBanner     => 'Estilo Nothing OS ativo. Destaque, cor dinâmica e cor da música estão desativados.';
  @override String get apNothingOledInherent     => 'O modo escuro do Nothing já é preto OLED por natureza. A opção OLED não é necessária.';
  @override String get apOledTitle               => 'Tema preto OLED';
  @override String get apOledBuiltIntoNothing    => 'Integrado ao modo escuro do Nothing';
  @override String get apOledPureBlack           => 'Fundos pretos puros quando o modo escuro está ativo';
  @override String get apCustomColorTooltip      => 'Cor personalizada';
  @override String get apColorWhenNothingPlays   => 'Cor quando nada está tocando';
  @override String get apColorWhenNothingPlaysSub => 'Destaque usado quando nenhuma faixa está tocando';
  @override String get apKeepLastArtworkTitle    => 'Manter a última cor da capa';
  @override String get apKeepLastArtworkSub      => 'Manter a última cor da capa em vez de redefinir quando nada está tocando';
  @override String get apDetailPagesSection      => 'Páginas de detalhes';
  @override String get apArtworkColorTheme       => 'Tema de cor da capa';
  @override String get apArtworkColorThemeSub    => 'As páginas de detalhes adaptam suas cores à cor dominante da capa';
  @override String get apNavBarSection           => 'Barra de navegação';
  @override String get apShowTabLabels           => 'Mostrar rótulos das abas';
  @override String get apShowTabLabelsSub        => 'Exibir os nomes das abas abaixo dos ícones';
  @override String get apInteractionsSection     => 'Interações';
  @override String get apHapticFeedbackSub       => 'Vibrações em toques, seleções e gestos';
  @override String get acctRemoveTitle          => 'Remover conta?';
  @override String acctRemoveBody(String username) => 'Remover @$username das suas contas?';
  @override String get acctRemoveAction         => 'Remover';
  @override String get acctAlreadyAddedOrFull   => 'Essa conta já foi adicionada ou a lista está cheia.';
  @override String acctAddedSuccess(String username) => '@$username adicionado com sucesso.';
  @override String get acctLogoutAllBody        => 'Todas as contas serão removidas. Você voltará para a tela de configuração.';
  @override String acctMyAccounts(int count, int max) => 'Minhas contas ($count/$max)';
  @override String get acctActive               => 'Ativa';
  @override String get acctTapSwitchToActivate  => 'Toque em "Trocar" para ativar';
  @override String get acctSwitch               => 'Trocar';
  @override String get acctAddAnAccount         => 'Adicionar uma conta';
  @override String acctSlotsRemaining(int n)    => '$n vaga(s) restante(s)';
  @override String acctMaxReached(int max)      => 'Máximo de $max contas atingido.';
  @override String get acctApiKeyInfo           => 'Cada conta pode usar uma chave de API diferente ou a mesma. Você encontra sua chave de API em last.fm/api/accounts.';
  @override String get acctLastfmProfileSection => 'Perfil do Last.fm';
  @override String get acctViewOnLastfm         => 'Ver no Last.fm';
  @override String get acctDangerZone           => 'Zona de perigo';
  @override String get acctLogoutAllSub         => 'Remover todas as contas e voltar para a configuração.';
  @override String get acctUsernameRequired     => 'O nome de usuário é obrigatório.';
  @override String get acctApiKeyRequired       => 'A chave de API é obrigatória.';
  @override String get acctUsernameLabel        => 'Usuário do Last.fm';
  @override String get acctSameApiKey           => 'Mesma chave de API da conta ativa';
  @override String get acctApiKeyLabel          => 'Chave de API';
  @override String get acctAdd                  => 'Adicionar';
  @override String get languageChangeNote => 'O idioma muda imediatamente em todo o app.';
  @override String get dashTotalScrobblesLabel  => 'Total de scrobbles';
  @override String get dashMemberSinceLabel     => 'Membro desde';
  @override String get dashCountryLabel         => 'País';
  @override String get dashArtistWeekLabel      => 'Artista #1 (semana)';
  @override String get dashAlbumWeekLabel       => 'Álbum #1 (semana)';
  @override String get dashTrackWeekLabel       => 'Faixa #1 (semana)';
  @override String get dashUniqueArtistsLabel   => 'Artistas únicos';
  @override String get dashUniqueTracksLabel    => 'Faixas únicas';
  @override String get dashUniqueAlbumsLabel    => 'Álbuns únicos';
  @override String get dashThisWeekLabel        => 'Esta semana';
  @override String get dashDayUnitShort         => 'd';
  @override String get setupEnableFavorites      => 'Ativar favoritos (opcional)';
  @override String get setupFavoritesExplain     => 'Sua chave secreta permite que o aplicativo adicione uma música aos favoritos, ou a remova, diretamente na sua conta do Last.fm.';
  @override String get setupSecretKeyLabel       => 'Chave secreta do Last.fm';
  @override String get favConnectInvalidSecret   => 'A chave secreta deve ter 32 caracteres.';
  @override String get favConnectDialogTitle     => 'Autorizar favoritos';
  @override String get favConnectDialogBody      => 'Autorize o app na página do Last.fm aberta no navegador e depois volte aqui para confirmar.';
  @override String get favConnectDialogConfirm   => 'Já autorizei';
  @override String get favConnectSuccess         => 'Favoritos ativados com sucesso!';
  @override String get favConnectError           => 'Não foi possível ativar os favoritos. Verifique se a chave secreta está correta e se você autorizou o LastStats no Last.fm e tente novamente.';
  @override String get acctApiKeysSection        => 'Chaves de API';
  @override String get acctSecretKeyLabel        => 'Chave secreta';
  @override String get acctSecretKeyNotSet       => 'Não definida';
  @override String get acctFavoritesExplain      => 'A chave secreta permite curtir (ou descurtir) faixas diretamente no Last.fm.';
  @override String get acctConnectFavorites      => 'Ativar favoritos';
  @override String get acctDisconnectFavorites   => 'Desativar favoritos';
  @override String get settingsFavoritesSection    => 'Favoritos';
  @override String get settingsFavoritesSectionSub => 'Mostra o número de favoritos nas estatísticas';
  @override String get settingsFavoritesNeedsKey   => 'Adicione sua chave secreta em Conta para ativar';
  @override String get favSectionTitle           => 'Favoritos';
  @override String get commonSeeMore             => 'Ver mais';
  @override String get favPageTitle              => 'Meus favoritos';
  @override String get favSearchHint             => 'Buscar uma faixa ou artista';
  @override String get favEmpty                  => 'Nenhum favorito ainda. Toque no coração de uma faixa para adicioná-la.';
  @override String get settingsLovedBadgeTitle => 'Selo de coração discreto';
  @override String get settingsLovedBadgeSub   => 'Mostra um pequeno coração nas faixas favoritas nas reproduções recentes, histórico e busca';
  @override String get favSortRecent   => 'Recentes';
  @override String get favSortOldest   => 'Antigos';
  @override String get favSortArtistAz => 'Artista A-Z';
  @override String get favSortTitleAz  => 'Título A-Z';
  @override String get favFolderSortCustom => 'Manual';
  @override String get favFoldersAll => 'Todos';
  @override String get favFolderNew => 'Nova pasta';
  @override String get favFolderNamePlaceholder => 'Nome da pasta';
  @override String get favFolderCustomEmojiTitle => 'Escolha um emoji';
  @override String get favFolderCustomEmojiHelper => 'Apenas um emoji, sem texto.';
  @override String get favFolderDescPlaceholder => 'Descrição (opcional)';
  @override String get favFolderRecentlyPlayed => 'Ouvidas recentemente';
  @override String get favFolderCreate => 'Criar';
  @override String get favFolderEdit => 'Editar pasta';
  @override String get favFolderDelete => 'Excluir';
  @override String get favFolderDeleteConfirm => 'Excluir esta pasta? As músicas não ficarão mais organizadas nela.';
  @override String get favFolderAssignTitle => 'Adicionar a uma pasta';
  @override String get favFolderEmoji => 'Emoji';
  @override String get favFolderColor => 'Cor';
  @override String get favFolderSave => 'Salvar';
  @override String get favFolderEmpty => 'Esta pasta está vazia. Mantenha pressionado o coração de uma faixa para adicioná-la aqui.';
  @override String get rankingsWholeYear       => 'Ano inteiro';
  @override String get chartsExportGeneratedOn => 'gerado em';
  @override String get faqQ1 => 'O LastStats faz scrobble da minha música?';
  @override String get faqA1 => DataSource.lb ? 'Não. O LastStats é um aplicativo de visualização: ele exibe os scrobbles já registrados na sua conta do ListenBrainz, mas não registra nenhum por conta própria.\n\nPara fazer scrobble automático da sua música, use um app dedicado como o Pano Scrobbler (disponível para Android).' : 'Não. O LastStats é um aplicativo de visualização: ele exibe os scrobbles já registrados na sua conta do Last.fm, mas não registra nenhum por conta própria.\n\nPara fazer scrobble automático da sua música, use um app dedicado como o Pano Scrobbler (disponível para Android).';
  @override String get faqQ3 => 'O app funciona no macOS ou em outras plataformas?';
  @override String get faqA3 => 'O LastStats é desenvolvido e testado no Android. O funcionamento em outras plataformas (macOS, Windows, Linux…) não é verificado, podem ocorrer bugs ou comportamentos inesperados.';
  @override String get faqQ4 => 'O LastStats é open source?';
  @override String get faqA4 => 'Sim! O código-fonte está disponível livremente no GitHub. O projeto é independente, feito com paixão por SanoBld. Sinta-se à vontade para contribuir, reportar bugs ou deixar uma estrela ⭐.';
  @override String get faqQ5 => 'Onde meus dados são armazenados?';
  @override String get faqA5 => DataSource.lb ? 'Apenas no seu dispositivo. O LastStats não tem servidor: seus scrobbles ficam em cache local para acesso rápido, e suas credenciais do ListenBrainz também ficam armazenadas localmente. Nada é enviado além da API oficial do ListenBrainz.' : 'Apenas no seu dispositivo. O LastStats não tem servidor: seus scrobbles ficam em cache local para acesso rápido, e suas credenciais do Last.fm também ficam armazenadas localmente. Nada é enviado além da API oficial do Last.fm.';
  @override String get faqQ6 => 'Como ativo os favoritos?';
  @override String get faqA6 => 'Com o Last.fm, vá a Definições > Conta e introduza a sua chave secreta (está junto da sua chave de API em last.fm/api/accounts). Com o ListenBrainz não é preciso acrescentar mais nada: basta o seu token. Depois de ligar, pode marcar faixas como favoritas diretamente na aplicação.';
  @override String get faqQ7 => 'O que \u00e9 um \'scrobble\'?';
  @override String get faqA7 => DataSource.lb ? 'Um scrobble \u00e9 uma faixa registrada como ouvida na sua conta do ListenBrainz \u2014 \u00e9 o termo oficial do ListenBrainz para \'uma escuta contabilizada\'. Todos os seus totais (artistas mais ouvidos, estat\u00edsticas etc.) s\u00e3o baseados nisso.' : 'Um scrobble \u00e9 uma faixa registrada como ouvida na sua conta do Last.fm \u2014 \u00e9 o termo oficial do Last.fm para \'uma escuta contabilizada\'. Todos os seus totais (artistas mais ouvidos, estat\u00edsticas etc.) s\u00e3o baseados nisso.';
  @override String get faqQ8 => 'Como funcionam os n\u00edveis e conquistas?';
  @override String get faqA8 => 'Seu n\u00edvel de conta cresce com o total de scrobbles (n\u00e3o h\u00e1 n\u00edvel m\u00e1ximo). Os cart\u00f5es tamb\u00e9m ganham uma borda (bronze \u2192 iridescente) de acordo com quantas vezes aquele artista/faixa/\u00e1lbum foi tocado. Tudo \u00e9 calculado automaticamente a partir das estat\u00edsticas j\u00e1 em cache local, sem chamadas de rede extras.';
  @override String get faqQ9 => 'Como funciona o modo de economia de energia?';
  @override String get faqA9 => 'O modo de economia de energia reduz a atividade do app para poupar bateria: o efeito de paralaxe ao inclinar o aparelho é desativado, a taxa de atualização da tela é limitada a cerca de 60 Hz, as atualizações em segundo plano ficam menos frequentes e as capas animadas e o brilho das insígnias são pausados. Imagens, exportações e cartões de compartilhamento mantêm a qualidade total.\n\nVocê pode deixá-lo sempre ativado, fazer com que siga a economia de bateria do próprio celular ou ativá-lo abaixo de um nível de bateria que você escolher. Você o encontra em Configurações > Economia de bateria.';
  @override String get faqQ10 => 'Como faço backup ou restauro meus dados?';
  @override String get faqA10 => 'Vá a Definições > Cópia de segurança. Pode exportar um ficheiro de cópia (com ou sem a sua chave do Last.fm ou o seu token do ListenBrainz) e importá-lo mais tarde ou noutro dispositivo.';
  @override String get faqQ11 => 'O aplicativo funciona offline?';
  @override String get faqA11 => 'Sim, até certo ponto. As estatísticas já carregadas continuam disponíveis offline graças ao cache local, mas é preciso conexão para buscar novos scrobbles.';
  @override String get faqQ12 => 'Posso mudar de conta ou de serviço?';
  @override String get faqA12 => 'Sim. Em Definições > Conta, termine a sessão e inicie-a novamente com outro nome de utilizador, ou escolha o outro serviço (Last.fm ou ListenBrainz) no ecrã de início de sessão. A cache local é reposta automaticamente para que os dados nunca se misturem.';
  @override String get faqQ13 => 'Como configuro as notificações?';
  @override String get faqA13 => 'Em Configurações > Notificações, você pode ativar um aviso quando uma sincronização terminar, escolher com que frequência os avisos aparecem ou desativar as notificações por completo, se preferir.';
  @override String get faqQ14 => 'Faltam imagens ou carregam sem parar. O que fazer?';
  @override String get faqA14 => 'Limpe o cache no app (Configurações > Cache) e depois no Android (Configurações > Apps > LastStats > Armazenamento > Limpar cache). Se as imagens continuarem faltando, faça um backup (Configurações > Backup), desinstale e reinstale o app e restaure o backup.';
  @override String get settingsPlatformDisabledByShowAll => 'Desativado: todos os links já estão sendo exibidos.';
  @override String get commonInDevelopment => 'Em desenvolvimento';
  @override String get commonSeeLess => 'Ver menos';
  @override String get commonShare => 'Compartilhar';
  @override String get newsCustomDate => 'Data personalizada';
  @override String get aboutShortcuts => 'Atalhos de teclado';
  @override String get aboutShortcutsSub => 'Disponíveis no PC / tela grande';
  @override String get shortcutSwitchTabs => 'Trocar de aba';
  @override String get shortcutSearch => 'Pesquisar';
  @override String get shortcutClose => 'Fechar uma ficha';
  @override String get shortcutRefresh => 'Atualizar';
  @override String get aboutDiscord => 'Entrar no Discord';
  @override String get aboutDiscordSub => 'Bate-papo, sugestões e anúncios ao vivo';
  @override String get achvTitle => 'Conquistas';
  @override String achvUnlocked(int unlocked, int total) => '$unlocked / $total desbloqueadas';
  @override String get achvCatListening => 'Audição';
  @override String get achvCatArtists => 'Artistas';
  @override String get achvCatAlbums => 'Álbuns';
  @override String get achvCatLoyalty => 'Fidelidade';
  @override String get achvDescListening => 'Total de faixas ouvidas (scrobbles), de todos os artistas.';
  @override String get achvDescArtists => 'Número de artistas diferentes ouvidos pelo menos uma vez.';
  @override String get achvDescAlbums => 'Número de álbuns diferentes ouvidos pelo menos uma vez.';
  @override String get achvDescLoyalty => DataSource.lb ? 'Tempo de conta no ListenBrainz.' : 'Tempo de conta no Last.fm.';
  @override String get achvCatTracks => 'Faixas';
  @override String get achvDescTracks => 'Número de faixas diferentes ouvidas.';
  @override String get achvCatPace => 'Ritmo';
  @override String get achvDescPace => 'Média de scrobbles por semana.';
  @override String get achvCatStreak => 'Sequência';
  @override String get achvDescStreak => 'A sequência mais longa de dias consecutivos com pelo menos uma audição.';
  @override String get achvCatMarathon => 'Maratona';
  @override String get achvDescMarathon => 'O maior número de audições em um único dia.';
  @override String get achvCatSocial => 'Social';
  @override String get achvDescSocial => 'O número de amigos ou perfis adicionados.';
  @override String get achvCatComparisons => 'Comparações';
  @override String get achvDescComparisons => 'O número de comparações de gosto musical feitas.';
  @override String get achvUnlockedBadge => 'Desbloqueado';
  @override String get achvLockedBadge => 'Bloqueado';
  @override String get dashRecap => 'Resumo';
  @override String get recapDay => 'Hoje';
  @override String get recapWeek => 'Esta semana';
  @override String get recapMonth => 'Este mês';
  @override String get recapScrobbles => 'faixas ouvidas';
  @override String get recapArtists => 'Artistas';
  @override String get recapTracks => 'Faixas';
  @override String get recapTopArtist => 'Artista';
  @override String get recapTopTrack => 'Faixa';
  @override String get recapTopAlbum => 'Álbum';
  @override String get recapAvgDay => 'Média/dia';
  @override String get recapNoData => 'Sem escutas neste período.';
  @override String get recapSeeFull => 'Ver resumo completo';
  @override String get recapTop10 => 'Top 10';

  // ── Discover filters ─────────────────────────────────────────────────────
  @override String get discoverSmartTitle => 'O filtro mais útil primeiro';
  @override String get discoverSmartSub => 'Conforme a hora, o dia e o que você mais usa';
  @override String get discoverForYou => 'Para você';
  @override String get discoverGlobalTrends => 'Tendências globais';
  @override String get discoverSrcForyou => 'Seu mix';
  @override String get discoverSrcOnthisday => 'Neste dia';
  @override String get discoverSrcFresh => 'Este mês';
  @override String get discoverSrcGenre => 'Seus gêneros';
  @override String get discoverSrcDeeper => 'Faixas escondidas';
  @override String get discoverSrcForgotten => 'Esquecidas';
  @override String get discoverSrcAlbums => 'Álbuns';
  @override String get discoverSrcCountry => 'Seu país';
  @override String get discoverTracks => 'Faixas';
  @override String get discoverArtists => 'Artistas';
  @override String get discoverWeek => 'semana';
  @override String get discoverMonth => 'mês';
  @override String get discoverYear => 'ano';
  @override String get discoverNothing => 'Ainda não há nada para mostrar';
  @override String discoverLike(String names) => 'Como $names';
  @override String get dashReorderSections => 'Mudar a ordem das seções';
  @override String get dashInfiniteTitle => 'Rolagem infinita';
  @override String get dashInfiniteSub => 'O Descobrir se repete e continua sugerindo mais';
  @override String get dashDiscoverTitle => 'Descobrir';
  @override String get dashDiscoverSub => 'Ideias de música para deslizar';
  @override String get dashSortButton => 'Ordenar';
  @override String get dashSortDone => 'Concluído';
  @override String get dashSortHint => 'Arraste para mudar a ordem';
  @override String get dashSortSmartNote => 'A ordem inteligente está ligada e pode mudar essa ordem conforme o momento.';
  @override String get dashSeparateRow => 'Em uma linha só dele';
  @override String dashFiltersOf(String group) => 'Filtros de “$group”';
  @override String get apShapeSingle => 'Uma só forma';
  @override String get mvSource => 'Fonte do vídeo';
  @override String get mvSrcAuto => 'Auto (Apple Music e depois YouTube)';
  @override String get mvSrcApple => 'Apenas Apple Music';
  @override String get mvSrcYt => 'Apenas YouTube (faixas)';
  @override String get mvQualityT => 'Qualidade do vídeo';
  @override String get mvQAuto => 'Auto';
  @override String get mvQLow => 'Economia (360p)';
  @override String get mvTypesT => 'Mostrar vídeo para';
  @override String get mvTracks => 'Faixas';
  @override String get mvAlbums => 'Álbuns';
  @override String get mvArtists => 'Artistas';
  @override String get mvModeT => 'Modo';
  @override String get mvModeBest => 'Recomendado';
  @override String get mvModeSaver => 'Economia';
  @override String get mvModeMax => 'Qualidade máxima';
  @override String get mvModeCustom => 'Personalizado';
  @override String get mvSrcYtFirst => 'YouTube e depois Apple Music';

  // ── API tab ──
  @override String get apiTitle => 'API';
  @override String get apiCardSub => 'Serviços usados, cotas e consumo';
  @override String get apiSumToday => 'Solicitações hoje';
  @override String get apiSumErrors => 'Erros';
  @override String get apiSumLimited => 'Limitadas';
  @override String get apiIntro => 'Os contadores cobrem apenas este dispositivo. Os provedores aplicam os limites por endereço IP, por isso outros apps na mesma rede também contam. O app desacelera ou ignora solicitações automaticamente para respeitá-los.';
  @override String get apiCatListening => 'Dados de audição';
  @override String get apiCatMetadata => 'Metadados musicais';
  @override String get apiCatArtwork => 'Capas';
  @override String get apiCatLyrics => 'Letras';
  @override String get apiCatTranslate => 'Tradução';
  @override String get apiCatUpdates => 'Atualizações e novidades';
  @override String get apiCatOther => 'Transferências de imagens';
  @override String get apiStatusIdle => 'Ainda não usada';
  @override String get apiStatusOk => 'OK';
  @override String get apiStatusNear => 'Perto do limite';
  @override String get apiStatusPaused => 'Em pausa';
  @override String get apiProviderLimit => 'Limite do fornecedor';
  @override String get apiNoLimit => 'Nenhum publicado';
  @override String get apiAppCeiling => 'Teto do app';
  @override String apiLimitPer(int n, String win) => '$n pedidos / $win';
  @override String get apiWinSecond => 'segundo';
  @override String get apiWinMinute => 'minuto';
  @override String get apiWinHour => 'hora';
  @override String apiWinSeconds(int s) => '$s segundos';
  @override String get apiWindowUsage => 'Janela atual';
  @override String get apiRemaining => 'Restantes';
  @override String apiResetsIn(String t) => 'Reinicia em $t';
  @override String apiPausedFor(String t) => 'Em pausa durante $t após uma resposta de limite atingido';
  @override String get apiToday => 'Hoje';
  @override String get apiLastHour => 'Última hora';
  @override String get apiTotal => 'Total';
  @override String get apiRateLimited => 'Respostas de limite atingido';
  @override String get apiSkipped => 'Ignoradas pelo app';
  @override String get apiLastCall => 'Última chamada';
  @override String get apiNever => 'Nunca';
  @override String get apiNoKey => 'Não requer chave API';
  @override String get apiSharedKey => 'Chave de teste pública compartilhada (plano gratuito)';
  @override String get apiUnofficial => 'Ponto de acesso não oficial: sem cota garantida, pode mudar ou ser bloqueado sem aviso.';
  @override String get apiKeyInUse => 'Chave em uso';
  @override String get apiOwnKey => 'A sua própria chave Last.fm';
  @override String apiBuiltinKey(int n, int total) => 'Chave integrada $n de $total';
  @override String get apiBackupOn => 'Chave de reserva: ativada';
  @override String get apiBackupOff => 'Chave de reserva: desativada';
  @override String get apiPerKey => 'Solicitações por chave (hoje / total)';
  @override String get apiLastfmNote => 'O Last.fm não publica nenhum valor: devolve o erro 29 quando um IP envia solicitações demais, e os termos dele proíbem contorná-lo. Cerca de 5 solicitações por segundo por IP é a orientação habitual; o app fica abaixo de 4.';
  @override String get apiStorageTitle => DataSource.lb ? 'Dados ListenBrainz armazenados' : 'Dados Last.fm armazenados';
  @override String apiStorageValue(String used, String cap) => '$used de $cap permitidos';
  @override String get apiStorageOver => DataSource.lb ? 'Acima do limite de 100 MB definido pelos termos da API do ListenBrainz. Limpe o histórico de scrobbles em Armazenamento para cumprir.' : 'Acima do limite de 100 MB definido pelos termos da API do Last.fm. Limpe o histórico de scrobbles em Armazenamento para cumprir.';
  @override String get apiReset => 'Repor contadores';
  @override String get apiLimiter => 'Limitar solicitações';
  @override String get apiLimiterSub => 'Desacelera as solicitações para respeitar os limites das APIs. Desligado = mais rápido, sem esperas.';
  @override String get apiResetBody => 'Todos os contadores de solicitações serão zerados.';
  @override String get apiResetDone => 'Contadores zerados';
}

// ══════════════════════════════════════════════════════════════════════════
//  Keyed strings (pt) — read through tx('key') / tx('key', {'n': '3'}).
//  Placeholders like {n} are replaced by tx(). Keys must exist in all 10
//  strings_xx.dart files (a missing one falls back to English, then French).
// ══════════════════════════════════════════════════════════════════════════
const Map<String, String> kTxPt = {
  'st_notif_on': 'Notificações ativadas',
  'st_notif_off': 'Notificações desativadas',
  'st_notif_count': '{n} tipos ativos',
  'st_notif_perm': 'Permissão do sistema necessária',
  'st_notif_none': 'Nenhum tipo de notificação escolhido',
  'st_sync_on': 'Sincronização automática ativada',
  'st_sync_off': 'Sincronização automática desativada',
  'st_sync_on_s': 'Seus dados se atualizam sozinhos.',
  'st_sync_off_s': 'Os dados só são atualizados quando você pede.',
  'st_bkp_on': 'Backup automático ativado',
  'st_bkp_off': 'Backup automático desativado',
  'st_bkp_on_s': 'Suas configurações são salvas automaticamente.',
  'st_bkp_off_s': 'Ative para nunca perder suas configurações.',
  'st_bkp_next': 'Próximo backup: {d}',
  'cmp_breakdown': 'O que aproxima vocês',
  'cmp_by_artists': 'Artistas',
  'cmp_by_genres': 'Gêneros',
  'cmp_by_tracks': 'Faixas',
  'cmp_by_albums': 'Álbuns',
  'eco_on': 'Economia de energia ativada',
  'eco_off': 'Economia de energia desativada',
  'eco_why_manual': 'Sempre ativada, por você',
  'eco_why_system': 'A economia de bateria do seu dispositivo está ativada',
  'eco_why_battery': 'A bateria está em {n}%',
  'eco_off_hint': 'Escolha abaixo quando ativar',
  'eco_trig': 'Quando ativar',
  'eco_sys_t': 'Quando a economia de bateria do dispositivo estiver ativada',
  'eco_sys_s': 'Acompanha o modo de economia de energia nativo do telefone e desativa junto com ele.',
  'eco_sys_na': 'Indisponível neste dispositivo (nenhuma economia de bateria do sistema detectada).',
  'eco_chg': 'O que muda',
  'eco_chg1': 'A paralaxe de movimento é desativado',
  'eco_chg2': 'A taxa de atualização da tela é limitada a cerca de 60 Hz',
  'eco_chg3': 'As atualizações em segundo plano ficam menos frequentes',
  'eco_chg4': 'As capas animadas e o brilho dos emblemas ficam em pausa',
  'eco_chg_note': 'Todo o resto mantém a qualidade total: imagens, exportações e cartões de compartilhamento.',
  'lib_section': 'Biblioteca',
  'lib_merge_t': 'Unir versões da mesma faixa',
  'lib_merge_s': 'Remasters, singles, (feat. …) e edições deluxe contam como uma só faixa ou álbum, com as reproduções somadas. Remixes, ao vivo e instrumentais continuam separados.',
  'lib_split_t': 'Separar colaborações',
  'lib_split_s': '"Gims & Damso" conta para Gims e para Damso em vez de ser um artista à parte. Bandas como "Simon & Garfunkel" continuam inteiras.',
  'lib_step_t': 'Sua biblioteca',
  'lib_step_s': 'Escolha como o aplicativo agrupa suas reproduções. Você pode alterar isso a qualquer momento nas configurações.',
  'bk_dash_t': 'Painel e inicialização',
  'bk_dash_s': 'Seções, cabeçalho, cartões de estatísticas, descobrir, aba inicial',
  'bk_notif_t': 'Notificações',
  'bk_notif_s': 'Resumos, marcos, novidades e selos',
  'bk_lib_t': 'Opções da biblioteca',
  'bk_lib_s': 'Unir versões, separar colaborações',
  'bk_prof_t': 'Perfis favoritos',
  'bk_prof_s': 'Os perfis do Last.fm que você favoritou',
  'about_legal_t': 'Avisos legais',
  'about_legal_site_t': 'Avisos legais e privacidade',
  'about_legal_site_s': 'Editor, dados tratados, serviços de terceiros, os seus direitos',
  'about_licenses_t': 'Licenças de código aberto',
  'about_licenses_s': 'Flutter e todos os pacotes usados',
  'about_legal_editor': 'Publicada por Sano Bld, programador independente. Contacte-nos no Discord ou nas issues do GitHub.',
  'about_legal_privacy': 'Os seus dados ficam no seu dispositivo e não guardamos nenhuma cópia. O app entra em contato diretamente com os serviços listados aqui, e cada um recebe no mínimo o seu endereço IP e a solicitação (por exemplo, o nome de um artista). A câmera só é usada para ler códigos QR. Não se destina a menores de 15 anos sem autorização dos pais.',
  'about_legal_marks': 'O LastStats é independente e não é afiliado nem aprovado pelo Last.fm, Spotify, YouTube, Apple, Deezer, TheAudioDB, MusicBrainz, Wikipedia ou GitHub. Os nomes e logótipos pertencem aos seus proprietários, tal como as capas e os metadados. Os textos da Wikipedia estão sob licença CC BY-SA.',
  'about_readme_t': 'README e atividade do projeto',
  'about_readme_s': 'Ler o README, últimos commits, workflows, versão, downloads',
  'fold_show': 'Mostrar ({n})',
  'fold_hide': 'Recolher',
  'readme_sub': 'O projeto e sua atividade',
  'readme_version': 'Versão',
  'readme_downloads': 'Downloads',
  'readme_stars': 'Estrelas',
  'readme_license': 'Licença',
  'readme_commits': 'Últimos commits',
  'readme_workflows': 'Últimos workflows',
  'readme_retry': 'Tentar novamente',
  'readme_github': 'Abrir no GitHub',
  'readme_failed': 'Não foi possível carregar (offline ou limite do GitHub atingido).',
  'ago_min': 'há {n} min',
  'ago_h': 'há {n} h',
  'ago_d': 'há {n} d',
  'load_restored': '{n} scrobbles restaurados',
  'load_ready': 'Pronto para importar',
  'load_connecting': 'Conectando ao Last.fm…',
  'load_done': 'Importação concluída',
  'txt_sec': 'Texto',
  'txt_size': 'Tamanho do texto',
  'txt_font': 'Fonte',
  'txt_font_def': 'Padrão (Android)',
  'font_import': 'Importar uma fonte',
  'font_import_s': 'Arquivo .ttf ou .otf (máx. 3 MB)',
  'font_remove': 'Remover a fonte importada',
  'font_bad': 'Não é possível usar esta fonte: o arquivo é inválido ou maior que 3 MB',
  'qs_l8_t': 'Fonte',
  'art_popular': 'Populares',
  'art_recent': 'Recentes',
  'bio_src_wiki': 'Fonte: Wikipédia',
  'bio_src_wiki_orig': 'Texto original · Wikipédia',
  'dash_motion_t': 'Capa animada no painel',
  'dash_motion_s': 'Reproduz o vídeo da faixa atual no cartão de reprodução e no cabeçalho. Requer as capas de vídeo.',
  'onb_cov_t': 'Capas, imagens e animações',
  'onb_cov_s': 'Escolha o formato das imagens, como as capas são exibidas e o estilo das animações.',
  'onb_sync_t': 'Sincronização e bateria',
  'onb_sync_s': 'Mantenha suas estatísticas atualizadas sem gastar muita bateria do telefone.',
  'onb_autosync_t': 'Sincronização automática',
  'onb_autosync_s': 'O aplicativo verifica regularmente, em segundo plano, se você tem novas reproduções.',
  'onb_freq': 'Frequência de verificação',
  'onb_every_h': 'A cada {h} horas',
  'onb_every_1h': 'A cada hora',
  'load_backup_note': 'Backup detectado: só os scrobbles mais recentes serão verificados.',
  'dash_nowplay': 'Tocando agora',
  'dash_stats': 'Estatísticas',
  'dash_recent': 'Reproduções recentes',
  'dash_discover': 'Descobrir',
  'dash_friends': 'Amigos',
  'dash_chart': 'Gráfico do painel',
  'dash_calendar': 'Calendário',
  'dash_monthly': 'Mensal',
  'cache_video_t': 'Capas animadas na memória',
  'cache_video_s': 'Memória de vídeo em uso: {mem} · {players} player(s) ativo(s) · {links} link(s) em cache',
  'cache_video_short': 'Capas animadas',
  'cache_video_cleared': 'Vídeos das capas animadas liberados da memória',
  'cache_memory_section': 'Memória',
  'cache_storage_section': 'Armazenamento',
  'lvl': 'Nível {n}',
  'lvl_history': 'Histórico de níveis',
  'set_mblur_t': "Desfoque de movimento",
  'menu_copied': "Copiado",
  'menu_select': "Selecionar",
  'sel_count': "{n} selecionados",
  'sel_remove': "Remover dos favoritos",
  'sel_cancel': "Cancelar",
  'menu_add_folder': "Adicionar a uma pasta",
  'menu_copy_title': "Copiar título",
  'menu_copy_both': "Copiar artista – título",
  'set_mblur_s': "Desfoque suave nas transições de página e aparições",
  'ui_widget_bg': "Fundo do widget",
  'ui_widget_bg_d': "Pôster usa as formas do tema; Liso é preto ou branco conforme claro/escuro; Nenhum é transparente",
  'ui_widget_bg_poster': "Pôster",
  'ui_widget_bg_plain': "Liso",
  'ui_widget_bg_none': "Nenhum",
  'about_insp_podium': "Inspiração: desfoque suave nas transições de entrada / saída",
  'about_insp_metrolist': "Inspiração: deslize + fade entre abas (Material 3)",
  'about_insp_m3skill': "Diretrizes de movimento: curvas, molas, eixo compartilhado",
  'ui_beta': "Beta",
  'ui_nothing_red_sub': "Vermelho #FF2020",
  'ui_nothing_yellow_sub': "+ Amarelo #FFC700",
  'set_living_t': 'Capas animadas',
  'set_living_s': 'As imagens se movem suavemente com um leve efeito de zoom e profundidade.',
  'set_motion_t': 'Capas em vídeo',
  'set_motion_s': 'Reproduz a capa animada em vídeo quando ela existe para a música.',
  'set_achv_t': 'Conquistas e níveis',
  'set_achv_s': 'Acompanhe suas metas, seus emblemas e o nível da sua conta.',
  'cache_img_limit_t': 'Limite do cache de fotos',
  'cache_img_limit_s': 'Capas, fotos de artistas e avatares. As mais antigas são removidas primeiro.',
  'cache_vid_limit_t': 'Limite do cache de vídeo',
  'cache_vid_limit_s': 'Capas animadas guardadas no dispositivo para reproduzir offline (Android).',
  'cache_video_off': 'Desativado',
  'cache_vid_disk_t': 'Capas animadas no armazenamento',
  'cache_vid_disk_s': '{size} · Capas animadas guardadas',
  'ap_harmony_title': 'Estilo de cor',
  'ap_harmony_mono': 'Monocromático',
  'ap_harmony_mono_sub': 'Um só tom, em diferentes intensidades. As superfícies neutras ficam sóbrias',
  'ap_harmony_tinted': 'Tingido',
  'ap_harmony_tinted_sub': 'Um só tom, e até os neutros (fundos, bordas, textos) ganham um leve matiz. Sem cinza neutro',
  'ap_harmony_classic': 'Clássico',
  'ap_harmony_classic_sub': 'Material You padrão, com vários tons complementares',
  'ap_harmony_vivid': 'Vivo',
  'ap_harmony_vivid_sub': 'Um só tom, mais saturado e intenso',
  'ap_harmony_soft': 'Suave',
  'ap_harmony_soft_sub': 'Um só tom, mais discreto, próximo do cinza',
  'gr_night1': 'Ainda acordado, {name}?',
  'gr_night2': 'Uma noite com música, {name}',
  'gr_night3': 'As noites soam melhor com música, {name}',
  'gr_morning1': 'Bom dia, {name}',
  'gr_morning2': 'Bem acordado, {name}?',
  'gr_morning3': 'Um ótimo começo de dia, {name}',
  'gr_afternoon1': 'Boa tarde, {name}',
  'gr_afternoon2': 'Que bom ver você de novo, {name}',
  'gr_afternoon3': 'Você voltou, {name}',
  'gr_evening1': 'Boa noite, {name}',
  'gr_evening2': 'Tenha uma ótima noite, {name}',
  'gr_evening3': 'Você voltou, {name}',
  'gr_weekend1': 'Bom fim de semana, {name}',
  'gr_weekend2': 'Aproveite o fim de semana, {name}',
  'gr_playing1': 'Em plena audição, {name}',
  'gr_playing2': 'Boa escolha, {name}',
  'gr_playing3': 'O som está ótimo, {name}',
  'gr_heavy1': 'Sempre um grande amante da música, {name}',
  'gr_heavy2': 'Os scrobbles não param, {name}',
  'gr_birthday1': 'Feliz aniversário de conta, {name}!',
  'gr_birthday2': 'Já são {years} ano(s) juntos, {name}!',
  'gr_catchup1': '{friend} está alcançando você, {name}!',
  'gr_catchup2': 'Cuidado, {friend} está logo atrás de você, {name}',
  'gr_christmas1': 'Feliz Natal, {name}!',
  'gr_christmas2': 'Boas festas, {name}',
  'gr_newyear1': 'Feliz Ano Novo, {name}!',
  'gr_newyear2': 'Um ano cheio de música, {name}!',
  'gr_easter1': 'Feliz Páscoa, {name}!',
  'gr_easter2': 'Tenha uma ótima Páscoa, {name}',
  'gr_spring1': 'A primavera chegou, {name}',
  'gr_spring2': 'Que tal uma playlist de primavera, {name}?',
  'gr_summer1': 'Clima de verão, {name}',
  'gr_summer2': 'Aproveite o sol, {name}',
  'gr_autumn1': 'Clima de outono, {name}',
  'gr_autumn2': 'As folhas caem, a música fica, {name}',
  'gr_winter1': 'Um inverno com música, {name}',
  'gr_winter2': 'Aqueça-se com música, {name}',
  'hdr_pick_t': 'Escolher uma imagem do dispositivo',
  'hdr_pick_s': 'Guardada no app e usada no lugar do link',
  'hdr_pick_set': 'Imagem do dispositivo em uso (substitui o link)',
  'hdr_remove_t': 'Remover a imagem do dispositivo',
  'hdr_too_big': 'Imagem muito grande (máximo 4 MB)',
  'hdr_invalid': 'Imagem inválida',
  'cache_confirm_t': 'Limpar este cache?',
  'cache_confirm_b': '{name} será apagado. Esta ação não pode ser desfeita.',
  'cache_api_limit_t': 'Limite de dados da API',
  'cache_api_limit_s': 'Tamanho máximo dos dados da API guardados. Os mais antigos são removidos primeiro.',
  'key_internal_use': 'Usar a chave interna do app',
  'key_internal_help': 'Opção de reserva: esta chave é compartilhada entre usuários. Ela pode atingir o limite ou parar de funcionar, e algumas funções podem falhar. Prefira usar a sua própria chave sempre que possível.',
  'key_internal_active': 'Chave interna do app',
  'key_fallback_title': 'Chave interna como reserva',
  'key_fallback_sub': 'A sua chave é usada primeiro. Se o Last.fm a recusar, o app tenta de novo automaticamente com a chave interna.',
  'key_use_own': 'Usar a minha própria chave API',
  'key_change_title': 'Mudar a chave API',
  'key_change_sub': 'Substitua a sua chave por outra ou passe para a chave interna do app.',
  'key_change_sub_internal': 'Você está usando a chave compartilhada do app. Adicione a sua própria chave para deixar de depender dos limites de outros usuários.',
  'key_change_intro': 'Informe uma nova chave de API para esta conta ou volte para a chave interna do app. O seu nome de usuário e as suas estatísticas não mudam.',
  'key_change_intro_internal': 'Esta conta usa atualmente a chave interna do app. Cole abaixo a sua própria chave de API do Last.fm para substituí-la. O seu nome de usuário e as suas estatísticas não mudam.',
  'key_change_hint': 'Uma chave de API tem 32 caracteres. Você pode criá-la ou encontrá-la em last.fm/api/accounts.',
  'key_change_invalid_len': 'Uma chave de API precisa ter exatamente 32 caracteres. Confira se você a copiou por inteiro.',
  'key_change_same': 'Esta conta já usa esta chave. Introduz uma diferente.',
  'key_change_check_failed': 'O Last.fm não aceitou esta chave. Confira se ela está correta e se você está conectado à internet, e tente novamente.',
  'key_change_favorites_warn': 'A conexão com os favoritos será removida, porque depende da chave antiga. Depois você poderá conectá-la de novo com a sua chave secreta.',
  'key_change_apply': 'Aplicar',
  'key_change_success': 'A chave API foi atualizada.',
  'key_internal_fav_note': 'Os favoritos precisam da sua própria chave de API e da sua chave secreta do Last.fm. Adicione a sua chave acima para poder ativá-los.',
  'faq_q15': 'Posso mudar minha chave API depois de entrar?',
  'faq_a15': 'Sim. Acesse Configurações > Conta e toque em "Mudar a chave API". Você pode substituir sua chave por outra, ou adicionar a sua se tiver escolhido a chave interna no início. Suas estatísticas continuam as mesmas, só é preciso configurar de novo a conexão com os favoritos.',
  'nothing_wip_badge': 'Em melhoria',
  'nothing_wip_msg': 'O estilo Nothing OS está sendo melhorado, por isso não está disponível no momento. Ele poderá ser ativado em uma versão futura.',
  'ui_play_preview': 'Reproduzir prévia',
  'ntf_test_title': '🔔 Notificação de teste',
  'ntf_test_body': 'As notificações do LastStats estão funcionando!',
  'ui_not_enough_data_yet_sy': 'Ainda não há dados suficientes — sincronize o histórico completo nas configurações.',
  'ui_level': 'Nível {level}',
  'ui_fetching': 'Buscando {currentYea}… ({yearIndex}/{totalYears})',
  'ui_which_chart': 'Qual gráfico?',
  'ui_which_period': 'Qual período?',
  'ui_all_time': 'Todo período',
  'ui_exporting': 'Exportando…',
  'ui_chart_not_available_fo': 'Este gráfico não está disponível para o período selecionado',
  'ui_could_not_generate_the': 'Não foi possível gerar a imagem. Tente novamente.',
  'ui_error': 'Algo deu errado',
  'ui_loading_history': 'Carregando histórico{yearLabel}… {pct}%',
  'ui_charts_will_be_more_ac': 'Os gráficos ficarão mais precisos depois de carregado.',
  'ui_load_the_full_history_': 'Carregue o histórico completo para acessar todos os anos.',
  'ui_load': 'Carregar',
  'ui_based_on_scrobbles_all': 'Baseado em {v_hourlyCou} scrobbles (todos os anos)',
  'ui_all_available_years': 'Todos os anos disponíveis',
  'ui_based_on_scrobbles_fro': 'Baseado em {v_hourlyCou} scrobbles de {v_selectedY}',
  'ui_based_on_recent_scrobb': 'Baseado em {v_hourlyCou} scrobbles recentes',
  'ui_analysing_your_last_20': 'Analisando seus últimos ~200 scrobbles',
  'ui_all_time_loading': 'Todo o período (dados de {v_selectedY} carregando)',
  'ui_all_time_2': 'Todo o período',
  'ui_export_a_chart': 'Exportar um gráfico',
  'ui_scrobble_progression': 'Progressão de scrobbles',
  'ui_your_musical_genres': 'Seus gêneros musicais',
  'ui_based_on_your_top_arti': 'Baseado nos seus artistas favoritos (todo o período)',
  'ui_listening_habits': 'Hábitos de escuta',
  'ui_album_distribution': 'Distribuição por álbum',
  'ui_listening_calendar': 'Calendário de escuta',
  'ui_daily_activity_to': 'Atividade diária — {first} a {last}',
  'ui_daily_activity_all_yea': 'Atividade diária — todos os anos',
  'ui_daily_activity': 'Atividade diária — {v_selectedY}',
  'ui_load_history_to_see': 'Carregue o histórico para ver {v_selectedY}',
  'ui_daily_activity_last_12': 'Atividade diária — últimos 12 meses',
  'ui_all_years': 'todos os anos',
  'ui_listening_streaks': 'Sequências de escuta',
  'ui_total': 'Total',
  'ui_avg_mo': 'Média/mês',
  'ui_best_month': 'Melhor mês',
  'ui_hourly_distribution': 'Distribuição por hora',
  'ui_activity_by_day_of_wee': 'Atividade por dia da semana',
  'ui_current_streak': 'Sequência atual',
  'ui_d': 'd',
  'ui_best_streak': 'Melhor sequência',
  'ui_best_streak_started_on': 'Melhor sequência iniciada em {bestStart}',
  'ui_no_data_for_this_perio': 'Sem dados para este período',
  'ui_load_history_to_displa': 'Carregue o histórico para exibir {what}',
  'ui_less': 'Menos',
  'ui_more': 'Mais',
  'ui_scan_a_profile': 'Escanear um perfil',
  'ui_lvl': 'Nív. {level}',
  'ui_qr_code': 'Código QR?',
  'ui_add_a_qr_code_to_the_s': 'Adicionar um código QR à imagem compartilhada, para que quem a vir possa escanear seu perfil?',
  'ui_no_qr': 'Sem QR',
  'ui_to_the_app': 'Para o app',
  'ui_to_last_fm': 'Para o Last.fm',
  'ui_compare_music_taste': 'Comparar gostos musicais',
  'ui_syncing_full_library': 'Sincronizando dados…',
  'ui_see_more': 'Ver mais',
  'ui_no_achievements_unlock': 'Nenhuma conquista desbloqueada ainda. Continue ouvindo para ganhar a primeira!',
  'ui_no_animated_cover_for_': 'Não há capa animada para este álbum',
  'ui_source': 'Fonte: {source}',
  'ui_view_on_last_fm': 'Ver no Last.fm',
  'ui_original_text_last_fm_': 'Texto original: Last.fm — Tradução: Google Translate',
  'ui_source_last_fm': 'Fonte: Last.fm',
  'ui_dark': 'Escuro',
  'ui_light': 'Claro',
  'ui_system': 'Sistema',
  'ui_colored_widgets': 'Widgets coloridos',
  'ui_tint_home_screen_widge': 'Aplica a cor de destaque aos widgets',
  'ui_search_settings': 'Pesquisar configuração…',
  'ui_no_settings_found': 'Nenhuma configuração corresponde à sua busca',
  'ui_all': 'Todas',
  'ui_battery_saver': 'Economia de bateria',
  'ui_save_battery_fewer_eff': 'Economize bateria, menos efeitos',
  'ui_musical_soulmates': 'Almas musicais gêmeas',
  'ui_great_compatibility': 'Ótima compatibilidade',
  'ui_some_common_ground': 'Alguns pontos em comum',
  'ui_fairly_different_taste': 'Gostos bem diferentes',
  'ui_worlds_apart_musically': 'Universos musicais opostos',
  'ui_this_is_your_own_profi': 'Este é o seu próprio perfil!',
  'ui_artists_from_your_hist': '{uniqueArti} artistas do seu histórico · biblioteca completa de {targetUser}',
  'ui_artists_from_your_hist_2': '{uniqueArti} artistas do seu histórico · top 200 de {targetUser}',
  'ui_full_library_api': 'Biblioteca completa (API)',
  'ui_top_200_artists_tracks': 'Top 200 artistas e faixas (API)',
  'ui_could_not_work_out_the': 'Não foi possível calcular a compatibilidade.',
  'ui_music_compatibility': 'Compatibilidade musical',
  'ui_analyzing_musical_tast': 'Analisando gostos musicais…',
  'ui_artist': '{v_totalArti} artista{v_totalArti2}',
  'ui_track': '{v_totalTrac} faixa{v_totalTrac2}',
  'ui_album': '{v_totalAlbu} álbum{v_totalAlbu2}',
  'ui_shared_tracks': 'Faixas em comum',
  'ui_shared_artists': 'Artistas em comum',
  'ui_no_shared_artists_foun': 'Nenhum artista em comum encontrado.',
  'ui_shared_albums': 'Álbuns em comum',
  'ui_play_count_unavailable': 'Contagem de reproduções indisponível para um dos dois.',
  'ui_you_listen_to_this_x_m': 'Você escuta isso {x}x mais que {theirUsern}.',
  'ui_listens_to_this_x_more': '{theirUsern} escuta isso {x}x mais que você.',
  'ui_you_both_listen_to_thi': 'Vocês dois escutam isso quase igualmente.',
  'ui_plays': '{plays} reproduções',
  'ui_compatibility': 'compatibilidade',
  'ui_you_both_love': 'VOCÊS DOIS AMAM',
  'ui_shared_top_artist': 'ARTISTA FAVORITO EM COMUM',
  'ui_achievements': 'Conquistas',
  'ui_qr_not_recognized_not_': 'QR não reconhecido — não é um perfil do LastStats/Last.fm',
  'ui_scan_a_profile_s_qr_co': 'Escaneie o código QR de um perfil',
  'ui_favorites': 'Favoritos',
  'ui_advanced_youtube_music': 'Cliente avançado do YouTube Music.',
  'ui_syncs_the_glyphs_of_no': 'Sincroniza os Glyphs dos telefones Nothing com a música.',
  'ui_sources': 'Fontes',
  'ui_official_flutter_docs_': 'Documentação oficial do Flutter.',
  'ui_official_material_3_gu': 'Guia oficial do Material 3 para Flutter.',
  'ui_flutter_api_reference_': 'Referência da API Flutter para o Material 3.',
  'ui_official_flutter_packa': 'Pacote oficial do Flutter para layouts adaptativos.',
  'ui_android_widgets': 'Widgets do Android',
  'ui_applies_the_accent_col': 'Aplica a cor de destaque ao fundo dos widgets da tela inicial. Desativado: branco ou preto puro.',
  'ui_turns_off_tilt_paralla': 'Desativa a paralaxe de movimento, limita a taxa de atualização da tela e desacelera as atualizações em segundo plano — o resto mantém a qualidade total (imagens, exportações, cartões de compartilhamento).',
  'ui_always_on': 'Sempre ativado',
  'ui_force_eco_mode_on_rega': 'Força o modo de economia, independentemente do nível da bateria.',
  'ui_auto_activate': 'Ativação automática',
  'ui_turn_on_below_a_batter': 'Ativar a economia de energia quando a bateria estiver baixa',
  'ui_switches_on_by_itself_': 'A economia de energia é ativada sozinha quando o nível da bateria fica baixo. Você poderá escolher o nível exato depois nas configurações.',
  'ui_threshold': 'Limite',
  'ui_choose_the_tab_display': 'Escolha a aba exibida ao iniciar o app.',
  'ui_the_selected_tab_will_': 'A aba selecionada aparecerá na próxima vez que o app for iniciado.',
  'ui_friends_sync': 'Sincronização de amigos',
  'ui_sync_frequency': 'Frequência de sincronização',
  'ui_daily': 'Todos os dias',
  'ui_resync_everyone': 'Ressincronizar tudo',
  'ui_version_history': 'Histórico de versões',
  'ui_could_not_load_release': 'Não foi possível carregar o histórico de versões. Verifique sua conexão e tente novamente.',
  'ui_installed_dev_build_un': 'Instalada: build de desenvolvimento (versão desconhecida)',
  'ui_installed': 'Instalada: {displayVer}',
  'ui_search_a_version_or_ch': 'Buscar uma versão ou changelog…',
  'ui_official': 'Oficial',
  'ui_no_release_matches_you': 'Nenhuma versão corresponde à sua busca.',
  'ui_latest': 'ÚLTIMA',
  'ui_installed_2': 'INSTALADA',
  'ui_no_description': 'Esta versão não tem descrição.',
  'ui_download': 'Baixar',
  'ui_view_release': 'Ver release',
  'ui_details': 'Detalhes',
  'ui_all_past_releases_chan': 'Todas as versões anteriores, changelogs e downloads',
  'ui_please_fill_both_field': 'Preencha os dois campos para continuar.',
  'svc_title': 'Escolha o seu serviço',
  'svc_sub': 'O LastStats lê as suas reproduções a partir de um destes dois serviços.',
  'svc_lfm_s': 'O seu histórico do Last.fm.',
  'svc_lfm_paid': 'Grátis',
  'svc_lb_s': 'Gratuito e de código aberto (MetaBrainz). Login simples com o seu token de usuário.',
  'svc_free': 'Grátis',
  'svc_back': 'Mudar de serviço',
  'lb_title': 'Conexão com o ListenBrainz',
  'lb_steps': '1. Crie uma conta gratuita do ListenBrainz ou faça login. 2. Abra as configurações do ListenBrainz. 3. Copie o seu token de usuário e cole-o aqui.',
  'lb_token': 'Token de usuário',
  'lb_create': 'Criar uma conta ListenBrainz',
  'lb_get_token': 'Obter o meu token',
  'lb_docs': 'Ajuda da API',
  'lb_connect': 'Ligar',
  'lb_invalid': 'Token inválido. Verifique-o nas configurações do ListenBrainz.',
  'lb_neterr': 'Não foi possível contactar o ListenBrainz. Verifique a sua ligação à Internet.',
  'lb_ok': 'ListenBrainz conectado ({name}).',
  'lb_empty': 'Cole o seu token para continuar.',
  'sw_title': 'Dados locais encontrados',
  'sw_body': 'O app já tem {n} reproduções guardadas localmente. O que fazer com o novo serviço?',
  'sw_transfer': 'Transferir',
  'sw_transfer_s': 'Envia estas reproduções para o ListenBrainz e mantém-nas no app.',
  'sw_merge': 'Mesclar',
  'sw_merge_s': 'Mantém os dados antigos e adiciona os do novo serviço. Em caso de conflito, o Last.fm tem prioridade.',
  'sw_fresh': 'Começar do zero',
  'sw_fresh_s': 'Apaga os dados locais e recarrega do novo serviço.',
  'sw_ok': 'OK',
  'sw_sending': 'A enviar reproduções… {done} / {total}',
  'sw_merging': 'A mesclar… {year}',
  'sw_fail': 'A transferência falhou. Os seus dados locais foram mantidos.',
  'lfm_create': 'Criar uma conta Last.fm',
  'conn_lb_desc': 'As suas reproduções são lidas do ListenBrainz com o seu token de usuário. Nenhuma solicitação é enviada ao Last.fm.',
  'acct_lb_token': 'Token do ListenBrainz',
  'acct_lb_info': 'O token fica nas configurações do ListenBrainz. Mantenha-o em segredo: ele dá acesso à sua conta.',
  'acct_lb_profile': 'Perfil do ListenBrainz',
  'acct_lb_view': 'Ver no ListenBrainz',
  'acct_switch': 'Mudar de serviço',
  'acct_switch_s': 'Passar do Last.fm para o ListenBrainz, ou o contrário',
  'ui_api_key_must_be_32_cha': 'A chave de API deve ter exatamente 32 caracteres.',
  'ui_profile_not_found': 'Perfil não encontrado. Verifique o nome de usuário e tente novamente.',
  'ui_chart_monthly': 'Barras mensais',
  'ui_chart_cumul': 'Progressão',
  'ui_chart_genres': 'Gêneros musicais',
  'ui_chart_habits': 'Hábitos de escuta',
  'ui_chart_artists': 'Distribuição de artistas',
  'ui_chart_albums': 'Distribuição de álbuns',
  'ui_chart_calendar': 'Calendário de escuta',
  'ui_chart_streaks': 'Sequências de escuta',
  'ui_band_night': 'Noite',
  'ui_band_morning': 'Manhã',
  'ui_band_afternoon': 'Tarde',
  'ui_band_evening': 'Noite',
  'qs_t1_t': 'Modo OLED',
  'qs_t1_s': 'Fundo preto puro, economiza energia em telas OLED',
  'qs_t2_t': 'Modo de economia de energia',
  'qs_t2_s': 'Menos animações e atualizações em segundo plano para economizar bateria',
  'qs_t3_t': 'Notificações de notícias',
  'qs_t3_s': 'Avisos de novidades, correções e anúncios',
  'qs_t4_t': 'Feedback tátil',
  'qs_t4_s': 'Vibrações curtas ao tocar, selecionar ou deslizar',
  'qs_t5_t': 'Conquistas',
  'qs_t5_s': 'Mostra as conquistas desbloqueadas e seu nível',
  'qs_l1_t': 'Cor de destaque',
  'qs_l2_t': 'Tema',
  'qs_l3_t': 'Idioma',
  'qs_l4_t': 'Plataforma musical',
  'qs_l5_t': 'Conta',
  'qs_l6_t': 'Sincronização',
  'qs_l7_t': 'Cache',
  'img_src_lastfm': 'Fonte: Last.fm',
  'img_src_ytmusic': 'Fonte: YouTube Music',
  'img_src_itunes': 'Fonte: Apple Music',
  'img_src_deezer': 'Fonte: Deezer',
  'img_src_audiodb': 'Fonte: TheAudioDB',
  'img_src_musicbrainz': 'Fonte: MusicBrainz',
  'img_src_wikipedia': 'Fonte: Wikipedia',
  'ds_type_artist': 'Artista',
  'ds_type_album': 'Álbum',
  'ds_type_track': 'Faixa',
  'pf_1': '👤 Perfil do usuário',
  'pf_2': '🎤 Top artistas — Geral',
  'pf_3': '💿 Top álbuns — Geral',
  'pf_4': '🎵 Top faixas — Geral',
  'pf_5': '⏱️ Reproduções recentes',
  'pf_6': '🗓️ Esta semana',
  'pf_7': '📅 Este mês',
  'pf_8': '📅 Últimos 3 meses',
  'pf_9': '📅 Últimos 6 meses',
  'pf_10': '📅 Últimos 12 meses',
  'pf_11': '📊 Histórico mensal',
  'pf_12': '❤️ Faixas curtidas',
  'pf_13': '🗓️ Top artistas — Semana',
  'pf_14': '🗓️ Álbuns e faixas — Semana',
  'ds_tier_next': '{n} / {next} para o próximo nível',
  'ds_tier_max': 'Nível máximo atingido 🎉',
  'ds_tier_first': 'Ouça esta faixa para desbloquear um primeiro nível (a partir de {n} reproduções).',
  'sl_import': 'Importando seus dados',
  'sl_done': 'Importado!',
  'sl_connect': 'Conectando ao Last.fm…',
  'sec_chart': 'Gráfico / calendário',
  'stat_avg_day': 'Média / dia',
  'stat_avg_week': 'Média / semana',
  'stat_days_active': 'Dias ativos',
  'stat_scrobbles_week': 'Scrobbles (semana)',
  'accent_purple': 'Roxo',
  'accent_blue': 'Azul',
  'accent_green': 'Verde',
  'accent_red': 'Vermelho',
  'accent_orange': 'Laranja',
  'accent_pink': 'Rosa',
  'accent_teal': 'Verde-azulado',
  'accent_neutral': 'Neutro',
  'shape_title': 'Formas das imagens',
  'shape_covers': 'Capas, artistas e álbuns',
  'shape_mix': 'Mistura',
  'shape_square': 'Quadrado',
  'shape_circle': 'Círculo',
  'shape_pick_one': 'Ou escolha uma só forma',
  'friend_listening': 'Ouvindo agora',
  'friend_offline': 'Offline',
  'tier_none': 'Sem nível',
  'src_title': 'Fontes',
  'src_scrobbles_meta': 'Scrobbles e metadados',
  'src_artwork': 'Capa',
  'src_audio_preview': 'Prévia de áudio',
  'src_video_artwork': 'Capa em vídeo',
  'tip_love': 'Adicionar aos favoritos',
  'rail_expand': 'Expandir barra lateral',
  'rail_collapse': 'Recolher barra lateral',
  'a11y_loading': 'Carregando',
  'bk_pick_folder': 'Escolher pasta do backup automático',
  'bk_save_title': 'Salvar backup do LastStats',
  'bk_pick_file': 'Escolher um arquivo de backup do LastStats',
  'nch_milestone_d': 'Avisa quando você atinge um marco de scrobbles',
  'nch_grand_d': 'Alertas especiais para grandes marcos (1K, 10K, 100K, 1M…)',
  'nch_recap_d': 'Resumos de audição diários e semanais',
  'nch_update_d': 'Avisa quando há uma nova versão do LastStats',
  'nch_news_d': 'Novidades, correções e anúncios sobre o LastStats',
  'nch_sync_d': 'Progresso ao sincronizar todo o seu histórico de scrobbles',
  'ntf_grand_1000000': 'Um milhão de scrobbles. É lendário. 🎸',
  'ntf_grand_500000': 'Meio milhão de scrobbles. Você não para nunca. 🎧',
  'ntf_grand_250000': '{n} scrobbles: a música nunca acaba. 🎶',
  'ntf_grand_100000': '{n} scrobbles! Você é um verdadeiro viciado em música. 🔥',
  'ntf_grand_50000': '{n} scrobbles. Realmente impressionante. 🎵',
  'ntf_grand_25000': '{n} scrobbles e você continua a todo vapor!',
  'ntf_grand_10000': '{n} scrobbles: você chegou aos cinco dígitos! 🎉',
  'ntf_grand_5000': '{n} scrobbles e continuando!',
  'ntf_grand_1000': 'Seus primeiros {n} scrobbles. A jornada começa. 🎵',
  'ntf_update_title': 'LastStats {v} disponível',
  'ntf_update_body': 'Uma nova versão está pronta para baixar.',
  'ntf_milestone_title': '🎵 Marco: {n} scrobbles',
  'ntf_milestone_body': 'Você acabou de alcançar {n} scrobbles no Last.fm 🎶',
  'ntf_daily_title': '📊 Resumo do dia · {d}',
  'ntf_weekly_title': '📅 Resumo semanal · {w}',
  'ntf_year_title': '👀 O seu resumo de {y} está pronto',
  'ntf_year_body': 'Descubra o seu {y} em música: artistas, faixas, álbuns e muito mais.',
  'ntf_recap_body': '{n} scrobbles · Top: {a}',
  'ntf_n_today': '{n} scrobbles hoje',
  'ntf_n_week': '{n} scrobbles esta semana',
  'ntf_top_artist': 'Artista mais ouvido: {a}',
  'ntf_update_avail': '🆕 Atualização disponível',
  'ntf_update_ready': 'LastStats {v} está pronto — toque para ver.',
  'ntf_sync_title': '🔄 Sincronizando scrobbles…',
  'ntf_sync_done': '✅ Scrobbles sincronizados',
  'ntf_sync_new': '{n} novo(s) scrobble(s) adicionado(s).',
  'ntf_grand_t': '{v} scrobbles!',
  'ntf_year': 'Ano {y}',
  'ntf_week': 'Semana {w}',
  'reorder': 'Reordenar',
  'sp_login_t': 'Login no Spotify',
  'sp_login_hint': 'Entre com o seu e-mail e a sua senha do Spotify. A janela fecha sozinha quando o login terminar.',
  'sp_risk_note': 'Atenção: esta função se baseia em chamadas não oficiais do Spotify, não em uma API oficial. O Spotify pode alterá-la ou bloqueá-la a qualquer momento, ela pode deixar de funcionar, e o seu uso pode ir contra os termos de uso do Spotify, o que pode levar a restrições na sua conta do Spotify. Use por sua conta e risco.',
  'sp_perf_note': 'Desempenho: a busca de Canvas executa um player web oculto em segundo plano e faz solicitações de rede extras. Isso pode gastar mais bateria, dados e memória e deixar o app um pouco mais lento. Remova o Spotify desta lista se perceber isso.',
  'sp_t': 'Spotify (Canvas)',
  'sp_on': 'Conectado',
  'sp_off': 'Não conectado',
  'sp_off_s': 'Você saiu do Spotify. Entre novamente para obter as capas animadas do Canvas.',
  'mv_ytdash_t': 'Também no painel',
  'mv_ytdash_s': 'Usar o YouTube para a capa animada ao fundo do perfil no painel (desativado por padrão)',
  'yr_title': 'Retrospectiva do ano',
  'yr_loading': 'Seu resumo está a caminho, aguarde…',
  'yr_error': 'Ops, não foi possível carregar seus scrobbles. Verifique sua conexão.',
  'yr_retry': 'Tentar de novo',
  'yr_empty': 'Nenhum scrobble em {year}… ano sabático?',
  'yr_intro_h': 'Seu ano de {year} em música',
  'yr_scrobbles': 'scrobbles',
  'yr_total_intro': 'Este ano, você ouviu nada menos que:',
  'yr_hours': 'Isso dá cerca de {h} horas de música. Seus ouvidos merecem uma medalha! (estimativa)',
  'yr_top_artist': 'Seu artista do coração',
  'yr_top_artists': 'Top artistas',
  'yr_top_tracks': 'Top faixas',
  'yr_top_albums': 'Top álbuns',
  'yr_plays': '{n} reproduções',
  'yr_months_h': 'Seu ano, mês a mês',
  'yr_months': 'Jan,Fev,Mar,Abr,Mai,Jun,Jul,Ago,Set,Out,Nov,Dez',
  'yr_best_month': 'Seu mês mais ativo: {m}, com {n} scrobbles. Esquentou!',
  'yr_best_day': 'Seu dia mais intenso: {d}, com {n} scrobbles. Os fones até soltaram fumaça!',
  'yr_when_h': 'Quando você ouve',
  'yr_p_night': 'Você ouve mais de madrugada: coruja de carteirinha',
  'yr_p_morning': 'Você ouve mais de manhã: café e playlist, dupla imbatível',
  'yr_p_day': 'Você ouve mais durante o dia: a trilha sonora dos seus dias',
  'yr_p_evening': 'Você ouve mais à noite: clima é com você',
  'yr_peak': 'Seu pico de audição é por volta das {h}h, e seu dia favorito é {d}.',
  'yr_streak_h': 'Sua constância de metrônomo',
  'yr_streak': 'dias',
  'yr_style': 'Personalizar',
  'yr_flame_h': 'Sua música em sequência',
  'yr_flame_s': 'reproduções durante sua sequência de {n} dias',
  'yr_day_h': 'Seu recorde com uma música',
  'yr_day_s': 'em um único dia, em {d}. Que paixão!',
  'yr_active': 'Você ouviu música em {n} dos {t} dias. E nos outros? Um silêncio suspeito…',
  'yr_disc_h': 'Descobertas',
  'yr_new': 'artistas descobertos este ano. Que curioso!',
  'yr_unique': 'No total, você ouviu {a} artistas e {t} faixas diferentes. Quanta variedade!',
  'yr_card_hours': 'horas (estimadas)',
  'yr_card_streak': 'dias seguidos',
  'yr_friends_h': 'Você contra seus amigos',
  'yr_rank': 'Você é o n.º {r} de {n}',
  'yr_you': 'Você',
  'yr_twin_h': 'Seu gêmeo musical',
  'yr_twin_s': 'Vocês têm {n} artistas favoritos em comum. Grandes mentes pensam igual!',
  'yr_top_track': 'Seu hit nº 1',
  'yr_top_album': 'Seu álbum de cabeceira',
  'yr_line_h': 'Seu ano, acumulado',
  'yr_cal_h': 'Seu ano em um calendário',
  'yr_share_h': 'Para onde vão suas reproduções',
  'yr_share_err': 'Ops, não foi possível criar a imagem. Tente novamente.',
  'yr_share_profile': 'Usar minha foto de perfil como fundo',
  'yr_months_full': 'janeiro,fevereiro,março,abril,maio,junho,julho,agosto,setembro,outubro,novembro,dezembro',
  'yr_months_gen': 'janeiro,fevereiro,março,abril,maio,junho,julho,agosto,setembro,outubro,novembro,dezembro',
  'yr_day_fmt': '{d} de {m}',
  'yr_weekdays_full': 'segunda-feira,terça-feira,quarta-feira,quinta-feira,sexta-feira,sábado,domingo',
  'sp_need': 'O Spotify precisa de login: Perfil > Página de conexão.',
  'conn_title': 'Conexões',
  'conn_btn_t': 'Página de conexão',
  'conn_btn_s': 'Last.fm, Spotify e chaves de API',
  'conn_sp_desc': 'Usado nos vídeos de capa (Canvas). É necessária uma conta Spotify.',
  'conn_connect': 'Conectar',
  'conn_disconnect': 'Desconectar',
  'conn_keys': 'Chaves de API',
  'conn_manage': 'Gerenciar conta',
  'conn_test': 'Testar Spotify',
  'conn_testing': 'Testando…',
  'conn_q_note': 'O Canvas do Spotify tem uma única qualidade. As opções de qualidade só valem para Apple Music e YouTube.',
  'conn_lfm_desc': 'O seu histórico do Last.fm é lido com a sua própria chave de API.',
  'conn_lfm_web': 'Entrar com o Last.fm',
  'lfm_login_t': 'Login no Last.fm',
  'lfm_login_hint': 'Entre no site do Last.fm. O aplicativo detectará o seu nome de usuário e fechará a janela.',
  'lfm_web_sub': 'Nenhuma chave de API é necessária: o aplicativo usa a própria chave integrada.',
  'lfm_manual_hint': 'Não foi possível encontrar o nome de usuário automaticamente. Digite-o abaixo depois de entrar.',
  'lfm_manual_label': 'Nome de usuário',
  'rec': 'recomendado',
  'not_rec': 'não recomendado',
  'sm_title': 'Método de conexão',
  'sm_key_t': 'Minha chave de API',
  'sm_key_s': 'Você tem seu próprio limite de uso e os favoritos ficam disponíveis.',
  'sm_builtin_t': 'Chave integrada',
  'sm_builtin_s': 'Apenas o seu nome de usuário é necessário. O limite de uso é compartilhado com os outros usuários.',
  'wl_title': 'Bem-vindo',
  'wl_sub': 'Introduza o seu nome de utilizador do Last.fm e a sua própria chave de API.',
  'sr_from_recent': 'Das suas pesquisas recentes',
  'sr_recent': 'Pesquisas recentes',
  'sr_suggestions': 'Sugestões',
  'sr_recommended': 'Recomendado',
  'sr_best': 'Melhores resultados',
  'cx_best_month': 'Melhor mês',
  'cx_active_days': 'Dias ativos',
  'cx_peak_hour': 'Hora de pico',
  'cx_top_artist': 'Artista nº 1',
  'cx_top_artists': 'Top artistas',
  'cx_by_month': 'Por mês',
  'cx_cumulative': 'Acumulado',
  'cx_clock': 'Relógio de audição',
  'cx_others': 'Outros',
  'cx_artist_distribution': 'Distribuição por artista',
  'cx_daypart': 'Momentos do dia',
  'cx_night': 'Madrugada',
  'cx_morning': 'Manhã',
  'cx_afternoon': 'Tarde',
  'cx_evening': 'Noite',
  'cx_intensity': 'Intensidade dos dias',
  'cx_days': 'dias',
  'cx_busiest': 'Dias mais intensos',
  'cx_weekend': 'Semana vs fim de semana',
  'up_title': 'Atualização',
  'up_downloading': 'Baixando…',
  'up_perm_title': 'Permissão necessária',
  'up_perm_body': 'Permita a instalação a partir do LastStats nas configurações do Android, volte aqui e toque em Tentar novamente.',
  'up_installing': 'A abrir a instalação…',
  'up_restart': 'O LastStats vai fechar e reiniciar.',
  'up_failed': 'Falha na transferência',
  'up_failed_body': 'Abra o link no navegador para instalar a atualização.',
  'up_retry': 'Tentar novamente',
  'up_browser': 'Abrir no navegador',
  'up_close': 'Fechar',
  'up_saved': 'Guardado em Transferências',
  'up_background': 'Continuar em segundo plano',
  'ntf_dl_section': 'Transferências',
  'ntf_dl_title': 'Notificações de transferência',
  'ntf_dl_sub': 'Barra de progresso durante as transferências, mesmo em segundo plano',
  'ntf_dl_ready': 'Transferência concluída',
  'ntf_dl_failed': 'Falha na transferência',
  'ntf_act_read': 'Marcar como lido',
  'ntf_act_read_all': 'Marcar tudo como lido',
  'ntf_act_install': 'Instalar',
  'ntf_dl_install_hint': 'Toque para instalar a atualização',
  'up_open_downloads': 'Abrir Transferências',
  'ic_title': 'Ícone do app',
  'ic_note': 'O ícone muda quando você sai do app, na lista de aplicativos. Na tela inicial, recoloque o app ou adicione um atalho com o botão abaixo.',
  'ic_default': 'Clássico',
  'ic_white': 'Claro',
  'ic_nothing_black': 'Nothing escuro',
  'ic_nothing_white': 'Nothing claro',
  'ic_blue': 'Azul',
  'ic_red': 'Vermelho',
  'ic_pin': 'Adicionar à tela inicial',
  'lbl_step1_t': 'Abra a página do seu token',
  'lbl_step1_s': 'Entre no ListenBrainz e copie o «Token de usuário».',
  'lbl_open': 'Abrir ListenBrainz',
  'lbl_step2_t': 'Cole o token',
  'lbl_paste': 'Colar',
  'lbl_detected': 'Token encontrado na área de transferência',
  'lbl_use': 'Usar',
  'lbl_format_ok': 'Formato de token válido',
  'lbl_format_bad': 'Um token parece-se com xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx',
  'lbl_err_format': 'Isso não é um token. Não digite o seu nome de usuário: copie o «Token de usuário» nas configurações do ListenBrainz.',
  'lbl_err_invalid': 'O ListenBrainz recusa este token. Verifique se está completo ou copie um novo.',
  'lbl_err_rate': 'O ListenBrainz pede para aguardar um momento. Tente novamente dentro de alguns segundos.',
  'lbl_err_server': 'O servidor do ListenBrainz não responde corretamente. Tente novamente daqui a pouco.',
  'lbl_err_net': 'Não foi possível acessar o ListenBrainz. Verifique a sua conexão.',
  'lbl_err_after': 'Início de sessão aceite, mas a abertura falhou: {e}',
  'lbl_options': 'Opções',
  'lbl_why': 'O token acelera a leitura do seu histórico e permite adicionar faixas aos favoritos.',
  'lbl_connected': 'Sessão iniciada como {u}',
  'svc_recommended': 'Recomendado',
  'lfm_seg_key': 'Minha chave',
  'lfm_seg_builtin': 'Chave integrada',
  'lfm_seg_web': 'Site',
  'acct_lb_change': 'Alterar token',
  'acct_lb_change_s': 'Cole um novo token do ListenBrainz',
  'acct_lb_changed': 'Token atualizado',
  'bk_keys_desc_lb': 'Escolha quais dados de login do ListenBrainz restaurar a partir deste backup.',
  'lbl_restore_bad': 'Este backup não contém um login utilizável.',
  'lbl_restored': 'Backup restaurado',
  'lbl_step3_t': 'Faça login',
  'lbl_api_lb': 'Usa o seu token do ListenBrainz. Limite: 1 solicitação por segundo, gerenciada automaticamente.',
  'lbl_key_needed': 'As chaves públicas estão desativadas: adicione a sua própria chave de API do Last.fm em Configurações › Conexões.',
  'lfm_lb_sec': 'Last.fm como reserva (modo ListenBrainz)',
  'lfm_lb_img': 'Imagens do Last.fm',
  'lfm_lb_img_s': 'Se nenhuma outra fonte tiver imagem, consultar o Last.fm.',
  'lfm_lb_meta': 'Detalhes do Last.fm',
  'lfm_lb_meta_s': 'Completa o que falta: ouvintes, reproduções, etiquetas, biografia, artistas semelhantes.',
  'lfm_lb_charts': 'Paradas e pesquisa do Last.fm',
  'lfm_lb_charts_s': 'Usadas apenas se o ListenBrainz não devolver nada.',
  'lfm_lb_note': 'Os dados do ListenBrainz vêm sempre primeiro. O Last.fm só completa o que falta, com a chave integrada. O teu histórico de audição nunca é lido do Last.fm.',
  'lfm_lb_nokey': 'Esta versão não tem chave do Last.fm integrada, por isso o Last.fm não pode ser usado aqui.',
  'lfm_lb_card': 'Usado apenas como reserva para imagens, detalhes e paradas (vê os interruptores acima).',
  'lfm_key_missing_build': 'Esta versão não inclui chave do Last.fm integrada (faltava o segredo LS_KEYS na compilação). Atualiza para uma versão mais recente.',
  'api_img_sec': 'Fontes de imagens',
  'api_img_sub': 'Arraste para ordenar. A primeira fonte ativa que encontrar uma imagem é usada.',
  'api_vid_sec': 'Fontes de vídeo',
  'api_img_clear': 'Limpar a cache de imagens (aplicar a nova ordem)',
  'api_img_cleared': 'Cache de imagens limpa',
  'api_help': '“Solicitações hoje”: número de chamadas enviadas aos serviços desde a meia-noite. “Erros”: chamadas que falharam (serviço fora do ar, acesso negado ou sem rede). “Limitadas”: respostas de “muitas solicitações” de um serviço, que fica em pausa por um tempo.',
  'err_bad_response': 'O servidor devolveu uma resposta inválida. O serviço pode estar indisponível ou em manutenção. Tente novamente dentro de alguns instantes.',
  'dash_offline_cache': 'Não foi possível ligar ao servidor. Estão a ser apresentados os dados guardados neste dispositivo.',
  'news_btn': 'Novidades',
  'news_btn_sub': 'Interrupções, manutenção e anúncios',
  'news_load_failed': 'Não foi possível carregar as novidades. Verifique a sua ligação à Internet e tente novamente.',
  'news_retry': 'Tentar novamente',
  'faq_lfm_h': 'Perguntas frequentes do Last.fm',
  'faq_lb_h': 'Perguntas frequentes do ListenBrainz',
  'ap_cov_section': 'Capas e conquistas',
  'faq_lfm_q1': 'Como obtenho uma chave de API do Last.fm?',
  'faq_lfm_a1': 'Inicie sessão no Last.fm, abra last.fm/api/account/create, indique um nome para a aplicação e uma breve descrição (o URL de retorno pode ficar vazio) e copie a «chave de API» apresentada em last.fm/api/accounts. Introduza-a no LastStats juntamente com o seu nome de utilizador do Last.fm. A chave é sua: o LastStats não tem nenhuma chave partilhada.',
  'faq_lfm_q4': 'Como chegam as minhas audições ao Last.fm?',
  'faq_lfm_a4': 'O LastStats limita-se a mostrar os seus scrobbles; não regista nenhum. Utilize uma aplicação de scrobbling ou um leitor compatível com o Last.fm (por exemplo, o Pano Scrobbler no Android), com sessão iniciada na sua conta do Last.fm.',
  'faq_lfm_q5': 'Porque é que os meus últimos scrobbles não aparecem?',
  'faq_lfm_a5': 'Verifique primeiro se o seu scrobbler funciona: a faixa tem de aparecer no seu perfil em last.fm. Depois, deslize para baixo para atualizar o LastStats. O Last.fm limita o número de pedidos que uma aplicação pode enviar, por isso o LastStats espaça as suas chamadas: um histórico muito grande pode demorar a sincronizar na primeira vez.',
  'faq_lb_q1': 'Onde encontro o meu token de utilizador do ListenBrainz?',
  'faq_lb_a1': 'Inicie sessão em listenbrainz.org, abra listenbrainz.org/settings/ e copie o «User token». Mantenha-o privado: identifica-o. No LastStats, introduza o seu nome de utilizador do ListenBrainz (o seu nome de utilizador do MusicBrainz) e o token. Fica apenas no seu dispositivo.',
  'faq_lb_q2': 'O ListenBrainz é gratuito?',
  'faq_lb_a2': 'Sim. O ListenBrainz é um projeto de código aberto da fundação sem fins lucrativos MetaBrainz e a sua utilização é gratuita. O LastStats só precisa do seu token de utilizador: não é preciso criar nenhuma chave de API. As suas audições são dados públicos publicados sob a licença CC0.',
  'faq_lb_q3': 'Porque é que as minhas estatísticas estão vazias ou em falta?',
  'faq_lb_a3': 'O ListenBrainz calcula as estatísticas nos seus próprios servidores, por isso podem demorar numa conta nova, após uma importação grande ou quando o serviço está muito solicitado. Nesse caso, a API responde simplesmente que ainda não há nada pronto. As suas audições aparecem primeiro e as estatísticas chegam mais tarde. Tente novamente daqui a pouco.',
  'faq_lb_q4': 'Como trago o meu histórico do Last.fm para o ListenBrainz?',
  'faq_lb_a4': 'Inicie sessão em listenbrainz.org (é necessária uma conta do MusicBrainz) e abra listenbrainz.org/import-data/ para importar as suas audições do Last.fm. Quando muitas pessoas importam ao mesmo tempo, pode demorar. Ao mudar de serviço, o LastStats também propõe transferir os scrobbles guardados no seu dispositivo.',
  'faq_lb_q5': 'Como envio as minhas audições para o ListenBrainz?',
  'faq_lb_a5': 'O LastStats limita-se a mostrar as suas audições. Para as registar, utilize um leitor ou uma aplicação de scrobbling compatível com o ListenBrainz, com sessão iniciada através do seu token; a lista de aplicações compatíveis está em listenbrainz.org. Lembre-se de que as suas audições são públicas.',
  'yr_ctx_month': 'Faixa mais ouvida ({m})',
  'yr_ctx_peak': 'Faixa mais ouvida a estas horas',
  'yr_ctx_artist': 'Faixa mais ouvida de {a}',
  'yr_ctx_disc': 'Faixa mais ouvida entre as suas descobertas',
  'yr_bg_full': 'Imagem em ecrã inteiro',
  'yr_bg_band': 'Imagem em faixa superior',
  'yr_bg_none': 'Sem imagem',
  'yr_sum_cover': 'Imagem do top 1',
  'yr_sum_profile': 'Perfil',
  'yr_sum_none': 'Nenhuma',
  'yr_open_h': '{year}: entre você e a música, rolou faísca',
  'yr_open_s': 'Vamos rebobinar?',
  'yr_guess_tip': 'Faça sua aposta',
  'yr_guess_ok': 'Na mosca! Você conhece seus ouvidos.',
  'yr_guess_no': 'Quase! Este é o número real:',
  'yr_pack_title': 'Seus artistas top',
  'yr_pack_cards': 'Cartas colecionáveis',
  'yr_pack_hint': 'Deslize para cima para abrir',
  'yr_pack_sfx': '*rasg*',
  'yr_rar_1': 'Lendária',
  'yr_rar_2': 'Épica',
  'yr_rar_3': 'Rara',
  'yr_myst_track': 'Reconhece esta melodia?',
  'yr_myst_album': 'Reconhece esta capa?',
  'yr_myst_btn': 'Revelar',
  'yr_myst_np': 'Faixa misteriosa…',
  'yr_link_h': 'O que une vocês',
  'yr_link_s': 'O ponto em comum: vocês vão de **{a}** a **{b}** sem transição. Vocês têm **{n}** artistas favoritos em comum. Impressionante.',
  'yr_link_s1': 'O ponto em comum: **{a}**. Vocês têm **{n}** artista favorito em comum. Já é um começo!',
  'yr_total_t': 'Foi um ano cheio de audições',
  'yr_total_s': 'Então fizemos as contas…',
  'yr_total_h': 'Suas audições em {year}',
  'yr_tier_1': 'Nada mal',
  'yr_tier_2': 'Impressionante',
  'yr_tier_3': 'Notável',
  'yr_tier_4': 'Monumental',
  'yr_first_h': 'Sua primeira música de {year}',
  'yr_first_s': 'Em {d} às {t}',
  'yr_q_artists': 'Quantos artistas diferentes você ouviu em {year}?',
  'yr_q_artists_r': 'artistas diferentes',
  'yr_pack_intro': 'Seus cinco favoritos estão escondidos aqui dentro…',
  'yr_q_month': 'Qual foi o seu mês mais intenso?',
  'yr_q_month_r': 'Seu mês recorde. Vamos olhar de perto?',
  'yr_st_t': 'Entre você e sua música rolou faísca',
  'yr_st_s': 'Então, qual é o seu status musical?',
  'yr_st_h': 'Seu status musical',
  'yr_st_tri': 'Triângulo amoroso',
  'yr_st_tri_s': 'Impossível escolher entre **{a}** e **{b}**: só **{n}** audições de diferença.',
  'yr_st_soul': 'Alma gêmea',
  'yr_st_soul_s': 'Só **{a}** representa **{p}%** das suas audições. É sério.',
  'yr_st_exp': 'Espírito explorador',
  'yr_st_exp_s': 'Seu top 10 é só **{p}%** das suas audições: você vai a todo lugar.',
  'yr_st_loyal': 'Fiel ao que gosta',
  'yr_st_loyal_s': 'Seu top 5 soma **{p}%** das suas audições. Você sabe do que gosta.',
  'yr_twinq_t': 'Você sabia que tinha um gêmeo?',
  'yr_twinq_s': 'Musicalmente falando, claro.',
  'yr_card_plays': 'Audições',
  'yr_card_share': 'Parte do ano',
  'yr_card_since': 'Desde',
  'yr_card_fav': 'Música favorita',
  'yr_card_tap': 'Toque em uma carta para destacá-la',
  'yr_sound_on': 'Ativar sons',
  'yr_sound_off': 'Desativar sons',
};
