import '../theme/m3_interaction.dart';
import 'package:flutter/material.dart';
import '../widgets/skeleton.dart';
import '../theme/m3_motion.dart';
import '../theme/m3_shapes.dart';
import 'package:flutter_svg/flutter_svg.dart';
import 'package:shared_preferences/shared_preferences.dart';
import 'package:url_launcher/url_launcher.dart';
import '../app_state.dart';
import '../l10n/l10n.dart';
import '../l10n/extra_strings.dart';
import '../supported_locales.dart';
import '../services/lastfm_service.dart';
import '../widgets/m3_components.dart';
import '../services/backup_service.dart';
import '../services/favorites_auth.dart';
import 'onboarding_flow.dart';
import 'home_screen.dart' show NewsLauncher;
import '../services/data_source.dart';
import '../services/source_switch.dart';
import '../services/account_manager.dart';
import '../services/lb_auth.dart';
import '../services/internal_keys.dart';
import '../services/lfm_in_lb.dart';
import '../widgets/brand_icon.dart';
import 'package:flutter/services.dart' show Clipboard;

// ══════════════════════════════════════════════════════════════════════════
//  SetupScreen — credentials entry (animated redesign)
// ══════════════════════════════════════════════════════════════════════════

class SetupScreen extends StatefulWidget {
  const SetupScreen({super.key});

  @override
  State<SetupScreen> createState() => _SetupScreenState();
}

class _SetupScreenState extends State<SetupScreen>
    with TickerProviderStateMixin, WidgetsBindingObserver {

  final _usernameCtrl = TextEditingController();
  final _displayNameCtrl = TextEditingController();

  bool    _enableFavorites = false;
  bool    _rememberMe      = true;
  bool    _isLoading       = false;
  String? _errorMessage;
  // Service choice: null = choice screen, 'lfm' = Last.fm form, 'lb' = ListenBrainz form
  String? _service;
  final _lbTokenCtrl = TextEditingController();
  bool _lbObscure = true;
  String _clipToken = '';      // a token found in the clipboard
  bool _lbShowOptions = false; // display-name field
  // "Both services" wizard: 0 = Last.fm, 1 = ListenBrainz, 2 = options
  int _bothStep = 0;
  final _bLfmCtrl = TextEditingController();
  String _bLfmUser = '';
  LbAuthResult? _bLb;
  String _bMain = 'lfm'; // which service is the main one
  bool _bMerge = true;

  // ── Animation controllers ──────────────────────────────────────────────
  late final AnimationController _entryCtrl; // staggered page entry (once)
  late final AnimationController _floatCtrl; // continuous logo float

  // Entry animations (driven by _entryCtrl 0→1 over 900 ms)
  late final Animation<double> _langFade;
  late final Animation<Offset> _langSlide;
  late final Animation<double> _logoScale;
  late final Animation<double> _logoFade;
  late final Animation<double> _cardFade;
  late final Animation<Offset> _cardSlide;
  late final Animation<double> _footerFade;

  // Continuous float offset in pixels (driven by _floatCtrl)
  late final Animation<double> _floatAnim;

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addObserver(this);
    localeNotifier.addListener(_onLocale);

    // Entry animation — runs once on open
    _entryCtrl = AnimationController(
      vsync: this,
      duration: const Duration(milliseconds: 1100),
    );

    _langFade  = CurvedAnimation(parent: _entryCtrl,
        curve: const Interval(0.0, 0.45, curve: M3Motion.emphasizedDecelerate));
    _langSlide = Tween<Offset>(begin: const Offset(0, -0.6), end: Offset.zero)
        .animate(CurvedAnimation(parent: _entryCtrl,
            curve: const Interval(0.0, 0.5, curve: M3Motion.emphasizedDecelerate)));

    _logoScale = Tween<double>(begin: 0.3, end: 1.0).animate(
        CurvedAnimation(parent: _entryCtrl,
            curve: const Interval(0.05, 0.75, curve: M3Motion.spatialDefault)));
    _logoFade  = CurvedAnimation(parent: _entryCtrl,
        curve: const Interval(0.1, 0.55, curve: M3Motion.emphasizedDecelerate));

    _cardSlide = Tween<Offset>(begin: const Offset(0, 0.10), end: Offset.zero)
        .animate(CurvedAnimation(parent: _entryCtrl,
            curve: const Interval(0.30, 0.95, curve: M3Motion.spatialDefault)));
    _cardFade  = CurvedAnimation(parent: _entryCtrl,
        curve: const Interval(0.35, 0.85, curve: M3Motion.emphasizedDecelerate));

    _footerFade = CurvedAnimation(parent: _entryCtrl,
        curve: const Interval(0.62, 1.0, curve: M3Motion.emphasizedDecelerate));

    _entryCtrl.forward();

    // Logo float — 2.6 s, repeating
    // The cookie behind the logo turns slowly (replaces the old floating).
    // Skipped when the system asks for reduced animations.
    _floatCtrl = AnimationController(
      vsync: this,
      duration: const Duration(seconds: 28),
    );
    if (!WidgetsBinding.instance.platformDispatcher.accessibilityFeatures
        .disableAnimations) {
      _floatCtrl.repeat();
    }
    _floatAnim = Tween<double>(begin: 0, end: 1).animate(_floatCtrl);
  }

  @override
  void dispose() {
    WidgetsBinding.instance.removeObserver(this);
    localeNotifier.removeListener(_onLocale);
    _usernameCtrl.dispose();
    _lbTokenCtrl.dispose();
    _bLfmCtrl.dispose();
    _displayNameCtrl.dispose();
    _entryCtrl.dispose();
    _floatCtrl.dispose();
    super.dispose();
  }

  void _onLocale() => setState(() {});

  Future<void> _setLocale(String code) async {
    localeNotifier.value = code;
    final prefs = await SharedPreferences.getInstance();
    await prefs.setString('ls_locale', code);
  }

  // Opens a scrollable bottom sheet listing every supported language.
  // Handles 50+ languages gracefully (unlike a row/wrap of chips).
  void _openLanguageSheet(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final text   = Theme.of(context).textTheme;
    showModalBottomSheet(
    sheetAnimationStyle: kM3SheetAnimation,
      context: context,
      backgroundColor: scheme.surface,
      shape: const RoundedRectangleBorder(
        borderRadius: BorderRadius.vertical(top: Radius.circular(24)),
      ),
      builder: (sheetContext) => SafeArea(
        child: ConstrainedBox(
          constraints: BoxConstraints(
            maxHeight: MediaQuery.of(sheetContext).size.height * 0.6,
          ),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              // Grab handle
              Padding(
                padding: const EdgeInsets.only(top: 10, bottom: 4),
                child: Container(
                  width: 36, height: 4,
                  decoration: BoxDecoration(
                    color: scheme.onSurfaceVariant.withValues(alpha: 0.3),
                    borderRadius: BorderRadius.circular(2),
                  ),
                ),
              ),
              Padding(
                padding: const EdgeInsets.fromLTRB(20, 8, 20, 12),
                child: Row(children: [
                  Text(L.settingsLanguage,
                      style: text.titleMedium?.copyWith(fontWeight: FontWeight.w800)),
                ]),
              ),
              Flexible(
                child: ListView.builder(
                  shrinkWrap: true,
                  padding: const EdgeInsets.only(bottom: 12),
                  itemCount: kSupportedLocales.length,
                  itemBuilder: (_, i) {
                    final lang     = kSupportedLocales[i];
                    final selected = localeNotifier.value == lang.code;
                    return ListTile(
                      onTap: () { _setLocale(lang.code); Navigator.pop(sheetContext); },
                      leading: Text(lang.flag, style: const TextStyle(fontSize: 22)),
                      title: Text(lang.nativeName,
                          style: text.bodyLarge?.copyWith(
                              fontWeight: selected ? FontWeight.w700 : FontWeight.w500)),
                      subtitle: Text(lang.englishName,
                          style: text.bodySmall?.copyWith(color: scheme.onSurfaceVariant)),
                      trailing: selected
                          ? Icon(Icons.check_rounded, color: scheme.primary)
                          : null,
                    );
                  },
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }

  // Restore a real backup .json file (picked via the native file dialog)
  // and fill the username/api key fields — replaces the old copy-paste flow.
  bool _restoring = false;

  Future<void> _restoreFromFile() async {
    setState(() { _restoring = true; _errorMessage = null; });
    final result = await BackupService.importFromFile();
    if (!mounted) return;
    setState(() => _restoring = false);

    if (result == null) return; // picker cancelled
    if (!result.success) {
      setState(() => _errorMessage = L.importInvalidFormat);
      return;
    }
    // A ListenBrainz backup: fill the token and connect, never the Last.fm form.
    if (result.isListenBrainz) {
      final tok = result.apiKey ?? '';
      if (!LbAuth.looksLikeToken(tok)) {
        setState(() { _service = 'lb'; _errorMessage = tx('lbl_restore_bad'); });
        return;
      }
      setState(() {
        _service = 'lb';
        _lbTokenCtrl.text = LbAuth.clean(tok);
        _errorMessage = null;
      });
      await _lbConnect();
      return;
    }
    if ((result.username ?? '').isEmpty) {
      setState(() => _errorMessage = tx('lbl_restore_bad'));
      return;
    }
    setState(() {
      _service           = 'lfm';
      _usernameCtrl.text = result.username!;
      _errorMessage      = null;
      if (secretKeyNotifier.value.isNotEmpty) _enableFavorites = true;
    });
  }

  Future<void> _open(String url) async {
    final uri = Uri.parse(url);
    if (await canLaunchUrl(uri)) {
      await launchUrl(uri, mode: LaunchMode.externalApplication);
    }
  }

  // ── ListenBrainz login ─────────────────────────────────────────────────
  @override
  void didChangeAppLifecycleState(AppLifecycleState state) {
    // Back from the ListenBrainz website: offer the token that was copied.
    if (state == AppLifecycleState.resumed && _service == 'lb') _checkClipboard();
  }

  Future<void> _checkClipboard() async {
    try {
      final d = await Clipboard.getData(Clipboard.kTextPlain);
      final t = d?.text ?? '';
      if (!mounted) return;
      if (t.isEmpty || t.length > 400 || !LbAuth.looksLikeToken(t)) {
        if (_clipToken.isNotEmpty) setState(() => _clipToken = '');
        return;
      }
      final tok = LbAuth.clean(t);
      if (tok == LbAuth.clean(_lbTokenCtrl.text)) return;
      setState(() => _clipToken = tok);
    } catch (_) {}
  }

  Future<void> _pasteToken() async {
    try {
      final d = await Clipboard.getData(Clipboard.kTextPlain);
      final t = d?.text ?? '';
      if (t.trim().isEmpty) return;
      setState(() { _lbTokenCtrl.text = LbAuth.clean(t); _errorMessage = null; _clipToken = ''; });
      if (LbAuth.looksLikeToken(t)) await _lbConnect();
    } catch (_) {}
  }

  String _lbError(LbAuthResult r) {
    final m = switch (r.status) {
      LbAuthStatus.empty       => tx('lb_empty'),
      LbAuthStatus.badFormat   => tx('lbl_err_format'),
      LbAuthStatus.invalid     => tx('lbl_err_invalid'),
      LbAuthStatus.rateLimited => tx('lbl_err_rate'),
      LbAuthStatus.server      => tx('lbl_err_server'),
      LbAuthStatus.network     => tx('lbl_err_net'),
      LbAuthStatus.ok          => '',
    };
    return r.detail.isEmpty ? m : '$m\n${r.detail}';
  }

  Future<void> _lbConnect() async {
    if (_isLoading) return;
    FocusManager.instance.primaryFocus?.unfocus();
    setState(() { _isLoading = true; _errorMessage = null; _clipToken = ''; });
    try {
      final r = await LbAuth.validate(_lbTokenCtrl.text);
      if (!mounted) return;
      if (!r.ok) {
        setState(() => _errorMessage = _lbError(r));
        return;
      }
      // An error after the check is NOT a network error: show it as is.
      try {
        final prefs = await SharedPreferences.getInstance();
        final fromLb = DataSource.lb;
        await LbAuth.save(r.userName, r.token);
        final customName = _displayNameCtrl.text.trim();
        if (customName.isNotEmpty) {
          displayNameNotifier.value = customName;
          await prefs.setString('ls_display_name', customName);
        }
        if (!mounted) return;
        await SourceSwitch.handle(context,
            fromLb: fromLb, toLb: true, username: r.userName, apiKey: r.token);
        if (!mounted) return;
        Navigator.of(context).pushReplacement(
          M3FadeThroughRoute<void>(
            builder: (_) => OnboardingFlow(username: r.userName, apiKey: r.token),
          ),
        );
      } catch (e) {
        if (mounted) {
          setState(() => _errorMessage = tx('lbl_err_after',
              {'e': e.toString().replaceFirst('Exception: ', '')}));
        }
      }
    } finally {
      if (mounted) setState(() => _isLoading = false);
    }
  }

  Widget _errorBox(ColorScheme scheme, TextTheme text) => AnimatedSize(
        duration: M3Motion.spatialFastDuration,
        curve: M3Motion.emphasized,
        alignment: Alignment.topCenter,
        child: _errorMessage == null
            ? const SizedBox(width: double.infinity)
            : Padding(
                padding: const EdgeInsets.only(top: 14),
                child: Container(
                  padding: const EdgeInsets.all(12),
                  decoration: BoxDecoration(
                    color: scheme.errorContainer,
                    borderRadius: BorderRadius.circular(16),
                  ),
                  child: Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
                    Icon(Icons.warning_amber_rounded,
                        color: scheme.onErrorContainer, size: 18),
                    const SizedBox(width: 8),
                    Expanded(child: Text(_errorMessage!,
                        style: text.bodySmall?.copyWith(color: scheme.onErrorContainer))),
                  ]),
                ),
              ),
      );

  // First screen: two clear choices, the free one first.
  List<Widget> _choiceWidgets(ColorScheme scheme, TextTheme text) => [
    Text(tx('svc_title'),
        style: text.headlineSmall?.copyWith(fontWeight: FontWeight.w800)),
    const SizedBox(height: 4),
    Text(tx('svc_sub'),
        style: text.bodyMedium?.copyWith(color: scheme.onSurfaceVariant)),
    const SizedBox(height: 18),
    _ServiceTile(
      icon: Icons.favorite_rounded,
      asset: 'assets/icons/listenbrainz.svg',
      title: 'ListenBrainz',
      subtitle: tx('svc_lb_s'),
      onTap: () => setState(() { _service = 'lb'; _errorMessage = null; _checkClipboard(); }),
    ),
    const SizedBox(height: 10),
    _ServiceTile(
      icon: Icons.graphic_eq_rounded,
      title: 'Last.fm',
      asset: 'assets/icons/lastfm.svg',
      subtitle: tx('svc_lfm_s'),
      onTap: () => setState(() { _service = 'lfm'; _errorMessage = null; }),
    ),
    const SizedBox(height: 10),
    _bothTile(),
    const SizedBox(height: 6),
    Wrap(alignment: WrapAlignment.center, spacing: 4, children: [
      M3LabelButton(
        kind: M3ButtonKind.text, height: 44, icon: Icons.open_in_new_rounded,
        label: tx('lb_create'),
        onTap: () => _open('https://listenbrainz.org/login/musicbrainz/?login_hint=register'),
      ),
      M3LabelButton(
        kind: M3ButtonKind.text, height: 44, icon: Icons.open_in_new_rounded,
        label: tx('lfm_create'),
        onTap: () => _open('https://www.last.fm/join'),
      ),
    ]),
  ];

  // Third choice: both services (set up in steps).
  Widget _bothTile() => _ServiceTile(
        icon: Icons.merge_type_rounded,
        title: tx('lfm_both_t'),
        subtitle: tx('lfm_both_s'),
        onTap: () => setState(() {
          _service = 'both'; _bothStep = 0; _errorMessage = null; _bLb = null;
        }),
      );

  Widget _backButton() => Align(
    alignment: Alignment.centerLeft,
    child: M3LabelButton(
      kind: M3ButtonKind.text, height: 44, icon: Icons.arrow_back_rounded,
      label: tx('svc_back'),
      onTap: () => setState(() {
        _service = null; _errorMessage = null; _clipToken = '';
      }),
    ),
  );

  List<Widget> _lfmIntro(ColorScheme scheme, TextTheme text) => [
    _backButton(),
    const SizedBox(height: 14),
  ];

  // ListenBrainz: open the page -> paste -> connect.
  List<Widget> _lbWidgets(ColorScheme scheme, TextTheme text) {
    final raw = _lbTokenCtrl.text;
    final typed = raw.trim().isNotEmpty;
    final fmtOk = LbAuth.looksLikeToken(raw);
    return [
      _backButton(),
      Text(tx('lb_title'),
          style: text.headlineSmall?.copyWith(fontWeight: FontWeight.w800)),
      const SizedBox(height: 14),
      _StepBlock(
        n: 1, title: tx('lbl_step1_t'), subtitle: tx('lbl_step1_s'),
        done: typed,
        child: M3LabelButton(
          kind: M3ButtonKind.tonal, expand: true,
          icon: Icons.open_in_new_rounded,
          label: tx('lbl_open'),
          onTap: () => _open('https://listenbrainz.org/settings/'),
        ),
      ),
      const SizedBox(height: 12),
      _StepBlock(
        n: 2, title: tx('lbl_step2_t'), subtitle: '',
        done: fmtOk,
        child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
          AnimatedSize(
            duration: M3Motion.spatialFastDuration,
            curve: M3Motion.emphasized,
            alignment: Alignment.topCenter,
            child: _clipToken.isEmpty
                ? const SizedBox(width: double.infinity)
                : Padding(
                    padding: const EdgeInsets.only(bottom: 10),
                    child: Container(
                      padding: const EdgeInsets.fromLTRB(12, 8, 8, 8),
                      decoration: BoxDecoration(
                        color: scheme.primaryContainer,
                        borderRadius: BorderRadius.circular(16),
                      ),
                      child: Row(children: [
                        Icon(Icons.content_paste_go_rounded,
                            size: 20, color: scheme.onPrimaryContainer),
                        const SizedBox(width: 10),
                        Expanded(child: Text(tx('lbl_detected'),
                            style: text.bodySmall?.copyWith(
                                color: scheme.onPrimaryContainer,
                                fontWeight: FontWeight.w600))),
                        FilledButton(
                          onPressed: _isLoading ? null : () {
                            setState(() {
                              _lbTokenCtrl.text = _clipToken;
                              _clipToken = '';
                            });
                            _lbConnect();
                          },
                          child: Text(tx('lbl_use')),
                        ),
                      ]),
                    ),
                  ),
          ),
          TextField(
            controller: _lbTokenCtrl,
            obscureText: _lbObscure,
            autocorrect: false,
            enableSuggestions: false,
            textInputAction: TextInputAction.go,
            onChanged: (_) => setState(() { _errorMessage = null; }),
            onSubmitted: (_) => _lbConnect(),
            decoration: _dec(scheme, tx('lb_token'), Icons.key_rounded,
                suffix: Row(mainAxisSize: MainAxisSize.min, children: [
                  IconButton(
                    icon: Icon(_lbObscure
                        ? Icons.visibility_outlined : Icons.visibility_off_outlined),
                    onPressed: () => setState(() => _lbObscure = !_lbObscure),
                  ),
                  IconButton(
                    tooltip: tx('lbl_paste'),
                    icon: const Icon(Icons.content_paste_rounded),
                    onPressed: _isLoading ? null : _pasteToken,
                  ),
                ])),
          ),
          AnimatedSize(
            duration: M3Motion.spatialFastDuration,
            curve: M3Motion.emphasized,
            alignment: Alignment.topCenter,
            child: !typed
                ? const SizedBox(width: double.infinity)
                : Padding(
                    padding: const EdgeInsets.only(top: 8, left: 4),
                    child: Row(children: [
                      Icon(fmtOk ? Icons.check_circle_rounded : Icons.info_outline_rounded,
                          size: 16,
                          color: fmtOk ? scheme.primary : scheme.onSurfaceVariant),
                      const SizedBox(width: 6),
                      Expanded(child: Text(
                          fmtOk ? tx('lbl_format_ok') : tx('lbl_format_bad'),
                          style: text.bodySmall?.copyWith(
                              color: fmtOk ? scheme.primary : scheme.onSurfaceVariant))),
                    ]),
                  ),
          ),
        ]),
      ),
      const SizedBox(height: 12),
      M3LabelButton(
        kind: M3ButtonKind.filled, expand: true, loading: _isLoading,
        icon: Icons.arrow_forward_rounded,
        label: _isLoading ? L.setupConnecting : tx('lb_connect'),
        onTap: _lbConnect,
      ),
      _errorBox(scheme, text),
      const SizedBox(height: 6),
      Align(
        alignment: Alignment.centerLeft,
        child: M3LabelButton(
          kind: M3ButtonKind.text, height: 44,
          icon: _lbShowOptions ? Icons.expand_less_rounded : Icons.tune_rounded,
          label: tx('lbl_options'),
          onTap: () => setState(() => _lbShowOptions = !_lbShowOptions),
        ),
      ),
      AnimatedSize(
        duration: M3Motion.spatialFastDuration,
        curve: M3Motion.emphasized,
        alignment: Alignment.topCenter,
        child: !_lbShowOptions
            ? const SizedBox(width: double.infinity)
            : Padding(
                padding: const EdgeInsets.only(top: 4, bottom: 6),
                child: TextField(
                  controller: _displayNameCtrl,
                  textInputAction: TextInputAction.done,
                  decoration: _dec(scheme, L.settingsDisplayNameLabel,
                      Icons.badge_outlined, hint: L.settingsDisplayNameHint),
                ),
              ),
      ),
      Padding(
        padding: const EdgeInsets.fromLTRB(4, 4, 4, 0),
        child: Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
          Icon(Icons.shield_outlined, size: 14, color: scheme.onSurfaceVariant),
          const SizedBox(width: 6),
          Expanded(child: Text(tx('lbl_why'),
              style: text.bodySmall?.copyWith(color: scheme.onSurfaceVariant))),
        ]),
      ),
    ];
  }

  // ── Both services: step 1 Last.fm, step 2 ListenBrainz, step 3 options ──
  Future<void> _bothNextLfm() async {
    final name = _bLfmCtrl.text.trim();
    if (name.isEmpty) { setState(() => _errorMessage = tx('ui_please_fill_both_field')); return; }
    final key = await InternalKeys.pick();
    if (key.isEmpty) { setState(() => _errorMessage = tx('lfm_key_missing_build')); return; }
    setState(() { _isLoading = true; _errorMessage = null; });
    try {
      final svc = LastFmService(apiKey: key, username: name);
      final d = await LfmInLb.allow(
          () => svc.directGet({'method': 'user.getInfo', 'user': name}));
      final u = d is Map ? d['user'] : null;
      if (u is! Map) throw Exception(tx('ui_profile_not_found'));
      if (!mounted) return;
      setState(() { _bLfmUser = '${u['name'] ?? name}'; _bothStep = 1; });
      _checkClipboard();
    } catch (err) {
      if (mounted) setState(() => _errorMessage = err.toString().replaceFirst('Exception: ', ''));
    } finally {
      if (mounted) setState(() => _isLoading = false);
    }
  }

  Future<void> _bothNextLb() async {
    if (_isLoading) return;
    FocusManager.instance.primaryFocus?.unfocus();
    setState(() { _isLoading = true; _errorMessage = null; _clipToken = ''; });
    try {
      final r = await LbAuth.validate(_lbTokenCtrl.text);
      if (!mounted) return;
      if (!r.ok) { setState(() => _errorMessage = _lbError(r)); return; }
      setState(() { _bLb = r; _bothStep = 2; });
    } finally {
      if (mounted) setState(() => _isLoading = false);
    }
  }

  Future<void> _bothFinish() async {
    final lb = _bLb;
    if (lb == null || _isLoading) return;
    setState(() { _isLoading = true; _errorMessage = null; });
    try {
      final prefs = await SharedPreferences.getInstance();
      final fromLb = DataSource.lb;
      final lfmKey = await InternalKeys.pick();
      final mainLb = _bMain == 'lb';
      // Both logins are kept; the main one decides what the app reads first.
      await prefs.setString('ls_merge_lfm_user', _bLfmUser);
      await prefs.setString('ls_lb_username', lb.userName);
      await prefs.setString('ls_lb_token', lb.token);
      String user, key;
      if (mainLb) {
        await LbAuth.save(lb.userName, lb.token);
        user = lb.userName; key = lb.token;
      } else {
        await prefs.setString('ls_username', _bLfmUser);
        await prefs.setString('ls_apikey', lfmKey);
        await prefs.remove('ls_secret_key');
        await prefs.remove('ls_session_key');
        await AccountManager.setSingle(AccountEntry(username: _bLfmUser, apiKey: lfmKey));
        await DataSource.set(listenbrainz: false);
        user = _bLfmUser; key = lfmKey;
      }
      await DataSource.setMerge(_bMerge);
      final customName = _displayNameCtrl.text.trim();
      if (customName.isNotEmpty) {
        displayNameNotifier.value = customName;
        await prefs.setString('ls_display_name', customName);
      }
      if (!mounted) return;
      await SourceSwitch.handle(context,
          fromLb: fromLb, toLb: mainLb, username: user, apiKey: key);
      if (!mounted) return;
      Navigator.of(context).pushReplacement(
        M3FadeThroughRoute<void>(
          builder: (_) => OnboardingFlow(username: user, apiKey: key),
        ),
      );
    } catch (err) {
      if (mounted) {
        setState(() => _errorMessage = tx('lbl_err_after',
            {'e': err.toString().replaceFirst('Exception: ', '')}));
      }
    } finally {
      if (mounted) setState(() => _isLoading = false);
    }
  }

  Widget _bothBack() => Align(
        alignment: Alignment.centerLeft,
        child: M3LabelButton(
          kind: M3ButtonKind.text, height: 44, icon: Icons.arrow_back_rounded,
          label: tx('svc_back'),
          onTap: () => setState(() {
            _errorMessage = null; _clipToken = '';
            if (_bothStep == 0) { _service = null; } else { _bothStep--; }
          }),
        ),
      );

  Widget _bothDots(ColorScheme scheme) => Row(
        mainAxisAlignment: MainAxisAlignment.center,
        children: [
          for (var i = 0; i < 3; i++)
            AnimatedContainer(
              duration: const Duration(milliseconds: 250),
              margin: const EdgeInsets.symmetric(horizontal: 4),
              width: i == _bothStep ? 24 : 8, height: 8,
              decoration: BoxDecoration(
                borderRadius: BorderRadius.circular(4),
                color: i <= _bothStep ? scheme.primary : scheme.surfaceContainerHighest,
              ),
            ),
        ],
      );

  List<Widget> _bothWidgets(ColorScheme scheme, TextTheme text) {
    final head = <Widget>[
      _bothBack(),
      Text(tx('lfm_both_t'),
          style: text.headlineSmall?.copyWith(fontWeight: FontWeight.w800)),
      const SizedBox(height: 10),
      _bothDots(scheme),
      const SizedBox(height: 14),
    ];
    if (_bothStep == 0) {
      return [
        ...head,
        _StepBlock(
          n: 1, title: tx('lfm_both_step1'), subtitle: tx('lfm_both_step1_s'),
          done: _bLfmCtrl.text.trim().isNotEmpty,
          child: TextField(
            controller: _bLfmCtrl,
            autocorrect: false,
            textInputAction: TextInputAction.go,
            onChanged: (_) => setState(() => _errorMessage = null),
            onSubmitted: (_) => _bothNextLfm(),
            decoration: _dec(scheme, L.setupUsernameLabel, Icons.person_outline_rounded),
          ),
        ),
        const SizedBox(height: 12),
        M3LabelButton(
          kind: M3ButtonKind.filled, expand: true, loading: _isLoading,
          icon: Icons.arrow_forward_rounded,
          label: tx('lfm_both_next'),
          onTap: _bothNextLfm,
        ),
        _errorBox(scheme, text),
      ];
    }
    if (_bothStep == 1) {
      final raw = _lbTokenCtrl.text;
      final fmtOk = LbAuth.looksLikeToken(raw);
      return [
        ...head,
        _StepBlock(
          n: 2, title: tx('lfm_both_step2'), subtitle: tx('lbl_step1_s'),
          done: fmtOk,
          child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
            M3LabelButton(
              kind: M3ButtonKind.tonal, expand: true,
              icon: Icons.open_in_new_rounded,
              label: tx('lbl_open'),
              onTap: () => _open('https://listenbrainz.org/settings/'),
            ),
            const SizedBox(height: 10),
            TextField(
              controller: _lbTokenCtrl,
              obscureText: _lbObscure,
              autocorrect: false,
              enableSuggestions: false,
              textInputAction: TextInputAction.go,
              onChanged: (_) => setState(() => _errorMessage = null),
              onSubmitted: (_) => _bothNextLb(),
              decoration: _dec(scheme, tx('lb_token'), Icons.key_rounded,
                  suffix: Row(mainAxisSize: MainAxisSize.min, children: [
                    IconButton(
                      icon: Icon(_lbObscure
                          ? Icons.visibility_outlined : Icons.visibility_off_outlined),
                      onPressed: () => setState(() => _lbObscure = !_lbObscure),
                    ),
                    IconButton(
                      tooltip: tx('lbl_paste'),
                      icon: const Icon(Icons.content_paste_rounded),
                      onPressed: _isLoading ? null : () async {
                        final d = await Clipboard.getData(Clipboard.kTextPlain);
                        final t = d?.text ?? '';
                        if (t.trim().isEmpty) return;
                        setState(() { _lbTokenCtrl.text = LbAuth.clean(t); _errorMessage = null; });
                      },
                    ),
                  ])),
            ),
          ]),
        ),
        const SizedBox(height: 12),
        M3LabelButton(
          kind: M3ButtonKind.filled, expand: true, loading: _isLoading,
          icon: Icons.arrow_forward_rounded,
          label: tx('lfm_both_next'),
          onTap: _bothNextLb,
        ),
        _errorBox(scheme, text),
      ];
    }
    // Step 3: main service + merge option
    Widget pick(String id, String title, String asset, IconData icon) => M3PressCard(
          color: _bMain == id ? scheme.primaryContainer : scheme.surfaceContainerHigh,
          padding: const EdgeInsets.all(12),
          onTap: () => setState(() => _bMain = id),
          child: Row(children: [
            BrandIcon(asset, icon, size: 24, color: scheme.onSurface),
            const SizedBox(width: 12),
            Expanded(child: Text(title,
                style: text.titleSmall?.copyWith(fontWeight: FontWeight.w800))),
            Icon(_bMain == id ? Icons.radio_button_checked_rounded : Icons.radio_button_off_rounded,
                color: _bMain == id ? scheme.primary : scheme.onSurfaceVariant),
          ]),
        );
    return [
      ...head,
      _StepBlock(
        n: 3, title: tx('lfm_both_step3'), subtitle: tx('lfm_both_step3_s'),
        done: false,
        child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
          pick('lfm', 'Last.fm', 'assets/icons/lastfm.svg', Icons.graphic_eq_rounded),
          const SizedBox(height: 8),
          pick('lb', 'ListenBrainz', 'assets/icons/listenbrainz.svg', Icons.favorite_rounded),
          const SizedBox(height: 6),
          SwitchListTile(
            contentPadding: EdgeInsets.zero,
            value: _bMerge,
            onChanged: (v) => setState(() => _bMerge = v),
            title: Text(tx('lfm_merge_t'), style: text.bodyMedium),
            subtitle: Text(tx('lfm_merge_s'),
                style: text.bodySmall?.copyWith(color: scheme.onSurfaceVariant)),
          ),
        ]),
      ),
      const SizedBox(height: 12),
      M3LabelButton(
        kind: M3ButtonKind.filled, expand: true, loading: _isLoading,
        icon: Icons.check_rounded,
        label: _isLoading ? L.setupConnecting : tx('lb_connect'),
        onTap: _bothFinish,
      ),
      _errorBox(scheme, text),
    ];
  }

  // Validate + connect
  Future<void> _launch() async {
    final username = _usernameCtrl.text.trim();
    if (username.isEmpty) {
      setState(() => _errorMessage = tx('ui_please_fill_both_field'));
      return;
    }
    // Key comes from the build secrets: one of the built-in keys, picked
    // once at random and kept on this device.
    final apiKey = await InternalKeys.pick();
    if (apiKey.isEmpty) {
      setState(() => _errorMessage = tx('lfm_key_missing_build'));
      return;
    }

    setState(() { _isLoading = true; _errorMessage = null; });

    try {
      final service  = LastFmService(apiKey: apiKey, username: username);
      final userInfo = await service.getUserInfo();

      if (userInfo == null) {
        throw Exception(
          tx('ui_profile_not_found'));
      }

      final fromLb = DataSource.lb;
      await DataSource.set(listenbrainz: false); // Last.fm mode
      if (_rememberMe) {
        final prefs = await SharedPreferences.getInstance();
        await prefs.setString('ls_username', username);
        await prefs.setString('ls_apikey',   apiKey);
        // Coming back from ListenBrainz: drop its account from the list
        if (fromLb) await AccountManager.setSingle(AccountEntry(username: username, apiKey: apiKey));
      } else {
        // A backup import (if used) writes credentials to disk straight
        // away, regardless of this checkbox — clear them here so "don't
        // remember me" is actually honored. In-memory notifiers are left
        // untouched, so favorites still work for the current session.
        final prefs = await SharedPreferences.getInstance();
        await prefs.remove('ls_username');
        await prefs.remove('ls_apikey');
        await prefs.remove('ls_secret_key');
        await prefs.remove('ls_session_key');
      }

      // Custom display name (optional) — stored regardless of "remember
      // me", same as the other appearance/behavior prefs.
      final customName = _displayNameCtrl.text.trim();
      if (customName.isNotEmpty) {
        displayNameNotifier.value = customName;
        final prefs = await SharedPreferences.getInstance();
        await prefs.setString('ls_display_name', customName);
      }

      // Optional: authorize favorites (loved tracks) — doesn't block setup on failure.
      if (_enableFavorites) {
        if (!mounted) return;
        await connectFavorites(
          context, username: username, apiKey: apiKey, secret: '',
        );
      }

      if (!mounted) return;
      await SourceSwitch.handle(context, fromLb: fromLb, toLb: false, username: username, apiKey: apiKey);
      if (!mounted) return;
      Navigator.of(context).pushReplacement(
        M3FadeThroughRoute<void>(
          builder: (_) => OnboardingFlow(
            username: username,
            apiKey:   apiKey,
          ),
        ),
      );
    } catch (e) {
      if (mounted) setState(() => _errorMessage = e.toString().replaceFirst('Exception: ', ''));
    } finally {
      if (mounted) setState(() => _isLoading = false);
    }
  }

  // Filled rounded field, same look for every input of the screen.
  InputDecoration _dec(ColorScheme scheme, String label, IconData icon,
      {String? hint, Widget? suffix}) {
    OutlineInputBorder b(Color c, double w) => OutlineInputBorder(
        borderRadius: BorderRadius.circular(18),
        borderSide: c == Colors.transparent
            ? BorderSide.none
            : BorderSide(color: c, width: w));
    return InputDecoration(
      labelText: label,
      hintText: hint,
      prefixIcon: Icon(icon),
      suffixIcon: suffix,
      filled: true,
      fillColor: scheme.surfaceContainerHighest,
      border: b(Colors.transparent, 0),
      enabledBorder: b(Colors.transparent, 0),
      focusedBorder: b(scheme.primary, 2),
    );
  }

  // Fade + slide up, driven by one entry animation.
  Widget _in(Animation<double> a, Widget child, [double dy = 0.08]) =>
      FadeTransition(
        opacity: a,
        child: SlideTransition(
          position: Tween<Offset>(begin: Offset(0, dy), end: Offset.zero)
              .animate(a),
          child: child,
        ),
      );

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final text   = Theme.of(context).textTheme;
    final size   = MediaQuery.of(context).size;

    return Scaffold(
      body: Stack(
        children: [
          _SetupBackground(scheme: scheme, size: size, spin: _floatAnim),
          SafeArea(
            child: Center(
              child: SingleChildScrollView(
                padding: const EdgeInsets.symmetric(horizontal: 20, vertical: 20),
                child: ConstrainedBox(
                  constraints: const BoxConstraints(maxWidth: 440),
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.stretch,
                    children: [
                      // ── Language pill (top right) ──
                      SlideTransition(
                        position: _langSlide,
                        child: FadeTransition(
                          opacity: _langFade,
                          child: Row(children: [
                            // News: outages, maintenance, announcements
                            _HeaderPill(
                              scheme: scheme, text: text,
                              tooltip: tx('news_btn_sub'),
                              leading: Icon(Icons.campaign_rounded,
                                  size: 20, color: scheme.primary),
                              label: tx('news_btn'),
                              onTap: () => NewsLauncher.open(context),
                            ),
                            const Spacer(),
                            _LangSelectorButton(
                              current: supportedLocaleFor(localeNotifier.value),
                              scheme: scheme, text: text,
                              onTap: () => _openLanguageSheet(context),
                            ),
                          ]),
                        ),
                      ),
                      const SizedBox(height: 20),

                      // ── Hero: logo on a slowly turning cookie ──
                      FadeTransition(
                        opacity: _logoFade,
                        child: ScaleTransition(
                          scale: _logoScale,
                          child: Column(children: [
                            SizedBox(
                              width: 140, height: 140,
                              child: Stack(alignment: Alignment.center, children: [
                                RotationTransition(
                                  turns: _floatAnim,
                                  child: Container(
                                    width: 140, height: 140,
                                    decoration: ShapeDecoration(
                                      color: Theme.of(context).brightness == Brightness.dark
                                          ? Colors.black : const Color(0xFFF5F5F5),
                                      shape: const M3CookieBorder(
                                          lobes: 9, amplitude: 0.07),
                                    ),
                                  ),
                                ),
                                // Logo stays still, only the star turns
                                SvgPicture.asset(
                                    'assets/icons/app_logo_${Theme.of(context).brightness == Brightness.dark ? 'white' : 'black'}.svg',
                                    width: 140, height: 140),
                              ]),
                            ),
                            const SizedBox(height: 14),
                            Text('LastStats',
                                style: text.displaySmall?.copyWith(
                                  fontWeight: FontWeight.w800,
                                  color: scheme.primary,
                                  letterSpacing: -1,
                                )),
                            const SizedBox(height: 4),
                            Text(L.setupTagline,
                                textAlign: TextAlign.center,
                                style: text.bodyMedium?.copyWith(
                                    color: scheme.onSurfaceVariant)),
                          ]),
                        ),
                      ),
                      const SizedBox(height: 28),

                      // ── Welcome + connection card ──
                      SlideTransition(
                        position: _cardSlide,
                        child: FadeTransition(
                          opacity: _cardFade,
                          child: Container(
                            padding: const EdgeInsets.all(20),
                            decoration: BoxDecoration(
                              color: scheme.surfaceContainer,
                              borderRadius: BorderRadius.circular(32),
                            ),
                            child: AnimatedSwitcher(duration: const Duration(milliseconds: 300), switchInCurve: Curves.easeOutCubic, switchOutCurve: Curves.easeInCubic, layoutBuilder: (cur, prev) => Stack(alignment: Alignment.topCenter, children: [...prev, ?cur]), transitionBuilder: (c, a) => FadeTransition(opacity: a, child: SlideTransition(position: Tween<Offset>(begin: const Offset(0.06, 0), end: Offset.zero).animate(a), child: c)), child: Column(key: ValueKey<String>(_service ?? 'choice'),
                              crossAxisAlignment: CrossAxisAlignment.stretch,
                              children: [
                                if (_service == null) ..._choiceWidgets(scheme, text)
                                else if (_service == 'lb') ..._lbWidgets(scheme, text)
                                else if (_service == 'both') ..._bothWidgets(scheme, text)
                                else ...[
                                  ..._lfmIntro(scheme, text),
                                Text(tx('wl_title'),
                                    style: text.headlineSmall?.copyWith(
                                        fontWeight: FontWeight.w800)),
                                const SizedBox(height: 4),
                                Text(tx('wl_sub'),
                                    style: text.bodyMedium?.copyWith(
                                        color: scheme.onSurfaceVariant)),
                                const SizedBox(height: 18),

                                // Fields (they grow / shrink with the method)
                                AnimatedSize(
                                  duration: M3Motion.spatialFastDuration,
                                  curve: M3Motion.emphasized,
                                  alignment: Alignment.topCenter,
                                  child: Column(
                                    crossAxisAlignment: CrossAxisAlignment.stretch,
                                    children: [
                                      ...[
                                        TextField(
                                          controller: _usernameCtrl,
                                          textInputAction: TextInputAction.next,
                                          autocorrect: false,
                                          decoration: _dec(scheme,
                                              L.setupUsernameLabel,
                                              Icons.person_outline_rounded),
                                        ),
                                        const SizedBox(height: 12),
                                      ],
                                      TextField(
                                        controller: _displayNameCtrl,
                                        textInputAction: TextInputAction.next,
                                        decoration: _dec(scheme,
                                            L.settingsDisplayNameLabel,
                                            Icons.badge_outlined,
                                            hint: L.settingsDisplayNameHint),
                                      ),
                                      ...[
                                        // Optional favorites (secret key)
                                        SwitchListTile(
                                          contentPadding: EdgeInsets.zero,
                                          value: _enableFavorites,
                                          onChanged: (v) => setState(
                                              () => _enableFavorites = v),
                                          title: Text(L.setupEnableFavorites,
                                              style: text.bodyMedium),
                                        ),
                                      ],
                                      SwitchListTile(
                                        contentPadding: EdgeInsets.zero,
                                        value: _rememberMe,
                                        onChanged: (v) =>
                                            setState(() => _rememberMe = v),
                                        title: Text(L.setupRememberMe,
                                            style: text.bodyMedium),
                                      ),
                                    ],
                                  ),
                                ),
                                const SizedBox(height: 12),

                                // Main button
                                M3LabelButton(
                                  kind: M3ButtonKind.filled,
                                  expand: true,
                                  loading: _isLoading,
                                  icon: Icons.arrow_forward_rounded,
                                  label: _isLoading
                                      ? L.setupConnecting
                                      : tx('conn_connect'),
                                  onTap: _launch,
                                ),

                                // Error message
                                AnimatedSize(
                                  duration: M3Motion.spatialFastDuration,
                                  curve: M3Motion.emphasized,
                                  alignment: Alignment.topCenter,
                                  child: _errorMessage == null
                                      ? const SizedBox(width: double.infinity)
                                      : Padding(
                                          padding: const EdgeInsets.only(top: 14),
                                          child: Container(
                                            padding: const EdgeInsets.all(12),
                                            decoration: BoxDecoration(
                                              color: scheme.errorContainer,
                                              borderRadius: BorderRadius.circular(16),
                                            ),
                                            child: Row(children: [
                                              Icon(Icons.warning_amber_rounded,
                                                  color: scheme.onErrorContainer,
                                                  size: 18),
                                              const SizedBox(width: 8),
                                              Expanded(child: Text(_errorMessage!,
                                                  style: text.bodySmall?.copyWith(
                                                      color: scheme.onErrorContainer))),
                                            ]),
                                          ),
                                        ),
                                ),
                                ]
                              ],
                            )),
                          ),
                        ),
                      ),
                      const SizedBox(height: 14),

                      // ── Restore a backup + API key link ──
                      _in(_footerFade, Column(
                        crossAxisAlignment: CrossAxisAlignment.stretch,
                        children: [
                          M3PressCard(
                            color: scheme.surfaceContainer,
                            padding: const EdgeInsets.all(16),
                            onTap: _restoring ? null : _restoreFromFile,
                            child: Row(children: [
                              M3CookieBadge(
                                color: scheme.tertiaryContainer,
                                size: 44,
                                child: Icon(Icons.upload_file_rounded,
                                    size: 22,
                                    color: scheme.onTertiaryContainer),
                              ),
                              const SizedBox(width: 14),
                              Expanded(child: Column(
                                crossAxisAlignment: CrossAxisAlignment.start,
                                children: [
                                  Text(L.setupRestoreBackup,
                                      style: text.titleSmall?.copyWith(
                                          fontWeight: FontWeight.w700)),
                                  Text(L.setupRestoreBackupSub,
                                      style: text.bodySmall?.copyWith(
                                          color: scheme.onSurfaceVariant)),
                                ],
                              )),
                              _restoring
                                  ? SizedBox(width: 20, height: 20,
                                      child: M3Spinner(color: scheme.primary))
                                  : Icon(Icons.chevron_right_rounded,
                                      color: scheme.onSurfaceVariant),
                            ]),
                          ),
                          const SizedBox(height: 12),
                        ],
                      )),
                    ],
                  ),
                ),
              ),
            ),
          ),
        ],
      ),
    );
  }
}

// ── Background: two big cookie shapes turning slowly ─────────────────────────
class _SetupBackground extends StatelessWidget {
  final ColorScheme scheme;
  final Size        size;
  final Animation<double> spin; // 0..1, looped slowly
  const _SetupBackground(
      {required this.scheme, required this.size, required this.spin});

  Widget _cookie(double d, Color c, int lobes, Animation<double> turns) =>
      RotationTransition(
        turns: turns,
        child: Container(
          width: d, height: d,
          decoration: ShapeDecoration(
            color: c,
            shape: M3CookieBorder(lobes: lobes, amplitude: 0.08),
          ),
        ),
      );

  @override
  Widget build(BuildContext context) {
    return IgnorePointer(
      child: Stack(children: [
        Positioned(
          top:   -size.width * 0.30,
          right: -size.width * 0.30,
          child: _cookie(size.width * 0.95,
              scheme.primary.withValues(alpha: 0.08), 7, spin),
        ),
        Positioned(
          bottom: -size.width * 0.35,
          left:   -size.width * 0.35,
          child: _cookie(size.width * 0.90,
              scheme.tertiary.withValues(alpha: 0.07), 5, ReverseAnimation(spin)),
        ),
      ]),
    );
  }
}

// ── Language selector button — shows current pick, opens a sheet ──────────────
class _LangSelectorButton extends StatelessWidget {
  final SupportedLocale current;
  final ColorScheme     scheme;
  final TextTheme       text;
  final VoidCallback    onTap;

  const _LangSelectorButton({
    required this.current,
    required this.scheme,
    required this.text,
    required this.onTap,
  });

  @override
  Widget build(BuildContext context) => _HeaderPill(
        scheme: scheme, text: text,
        leading: Text(current.flag, style: const TextStyle(fontSize: 18)),
        label: current.nativeName,
        trailing: Icon(Icons.expand_more_rounded,
            size: 20, color: scheme.onSurfaceVariant),
        onTap: onTap,
      );
}

/// Pill used in the top bar of the login screen (News, Language): same
/// shape, height, color and pressed effect as the rest of the app.
class _HeaderPill extends StatelessWidget {
  final ColorScheme scheme;
  final TextTheme   text;
  final Widget      leading;
  final String      label;
  final Widget?     trailing;
  final String?     tooltip;
  final VoidCallback onTap;

  const _HeaderPill({
    required this.scheme,
    required this.text,
    required this.leading,
    required this.label,
    required this.onTap,
    this.trailing,
    this.tooltip,
  });

  @override
  Widget build(BuildContext context) {
    const shape = StadiumBorder();
    Widget pill = Material(
      color: scheme.surfaceContainerHigh,
      shape: shape,
      child: M3InkWell(
        customBorder: shape,
        onTap: onTap,
        child: ConstrainedBox(
          constraints: const BoxConstraints(minHeight: 44),
          child: Padding(
            padding: const EdgeInsets.symmetric(horizontal: 16),
            child: Row(mainAxisSize: MainAxisSize.min, children: [
              leading,
              const SizedBox(width: 8),
              Flexible(
                child: Text(
                  label,
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                  style: text.labelLarge?.copyWith(
                    color: scheme.onSurface,
                    fontWeight: FontWeight.w700,
                  ),
                ),
              ),
              if (trailing != null) ...[const SizedBox(width: 4), trailing!],
            ]),
          ),
        ),
      ),
    );
    if (tooltip != null) pill = Tooltip(message: tooltip!, child: pill);
    return Semantics(button: true, label: label, child: pill);
  }
}

// ── Service choice tile (Last.fm / ListenBrainz) ──────────────────────
class _ServiceTile extends StatelessWidget {
  final IconData icon;
  final String title, subtitle;
  final VoidCallback onTap;
  final String? asset; // real logo, tinted
  const _ServiceTile({
    this.asset,
    required this.icon,
    required this.title,
    required this.subtitle,
    required this.onTap,
  });

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final text = Theme.of(context).textTheme;
    return M3PressCard(
      color: scheme.surfaceContainerHigh,
      padding: const EdgeInsets.all(14),
      onTap: onTap,
      child: Row(children: [
        M3CookieBadge(
          color: scheme.secondaryContainer,
          size: 48,
          child: asset != null
              ? BrandIcon(asset!, icon, size: 26, color: scheme.onSecondaryContainer)
              : Icon(icon, size: 24, color: scheme.onSecondaryContainer),
        ),
        const SizedBox(width: 14),
        Expanded(
          child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
            Wrap(spacing: 8, runSpacing: 4, crossAxisAlignment: WrapCrossAlignment.center, children: [
              Text(title, style: text.titleMedium?.copyWith(fontWeight: FontWeight.w800)),
            ]),
            const SizedBox(height: 4),
            Text(subtitle,
                style: text.bodySmall?.copyWith(color: scheme.onSurfaceVariant)),
          ]),
        ),
        const SizedBox(width: 8),
        Icon(Icons.chevron_right_rounded, color: scheme.onSurfaceVariant),
      ]),
    );
  }
}

// ── One numbered step of the ListenBrainz login ───────────────────────────
class _StepBlock extends StatelessWidget {
  final int n;
  final String title, subtitle;
  final bool done;
  final Widget child;
  const _StepBlock({
    required this.n,
    required this.title,
    required this.subtitle,
    required this.done,
    required this.child,
  });

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final text = Theme.of(context).textTheme;
    return Container(
      padding: const EdgeInsets.all(14),
      decoration: BoxDecoration(
        color: scheme.surfaceContainerHigh,
        borderRadius: BorderRadius.circular(24),
      ),
      child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
        Row(children: [
          AnimatedContainer(
            duration: const Duration(milliseconds: 250),
            width: 28, height: 28,
            alignment: Alignment.center,
            decoration: BoxDecoration(
              shape: BoxShape.circle,
              color: done ? scheme.primary : scheme.secondaryContainer,
            ),
            child: done
                ? Icon(Icons.check_rounded, size: 18, color: scheme.onPrimary)
                : Text('$n', style: text.labelLarge?.copyWith(
                    fontWeight: FontWeight.w800,
                    color: scheme.onSecondaryContainer)),
          ),
          const SizedBox(width: 10),
          Expanded(child: Text(title,
              style: text.titleSmall?.copyWith(fontWeight: FontWeight.w800))),
        ]),
        if (subtitle.isNotEmpty) ...[
          const SizedBox(height: 6),
          Text(subtitle,
              style: text.bodySmall?.copyWith(color: scheme.onSurfaceVariant)),
        ],
        const SizedBox(height: 12),
        child,
      ]),
    );
  }
}
