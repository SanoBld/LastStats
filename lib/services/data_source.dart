// lib/services/data_source.dart
// Which service the app reads the listening data from.
//   Last.fm      -> everything works as before
//   ListenBrainz -> Last.fm is only a backup (see lfm_in_lb.dart)
// Merge option: both accounts are linked; the history is downloaded from
// both services and joined (see history_merge.dart). [lb] stays the MAIN one.
import 'package:shared_preferences/shared_preferences.dart';

class DataSource {
  /// true = ListenBrainz is the main service
  static bool lb = false;

  /// true = history of both services is merged
  static bool merge = false;

  static Future<void> load() async {
    final p = await SharedPreferences.getInstance();
    if (p.getString('ls_source') == null) {
      final loggedIn = (p.getString('ls_username') ?? '').isNotEmpty &&
          (p.getString('ls_apikey') ?? '').isNotEmpty;
      if (loggedIn) {
        await p.setString('ls_source', 'lfm');
        await p.setString('ls_cache_source', 'lfm');
      }
    }
    lb = p.getString('ls_source') == 'lb';
    merge = p.getBool('ls_merge') ?? false;
  }

  static Future<void> set({required bool listenbrainz}) async {
    lb = listenbrainz;
    final p = await SharedPreferences.getInstance();
    await p.setString('ls_source', listenbrainz ? 'lb' : 'lfm');
  }

  static Future<void> setMerge(bool on) async {
    merge = on;
    final p = await SharedPreferences.getInstance();
    await p.setBool('ls_merge', on);
  }

  /// Both accounts known? (Last.fm name + ListenBrainz name and token)
  static Future<({String lfmUser, String lbUser, String lbToken})> accounts() async {
    final p = await SharedPreferences.getInstance();
    final lfm = (p.getString('ls_merge_lfm_user') ??
            (lb ? '' : p.getString('ls_username') ?? '')).trim();
    return (
      lfmUser: lfm,
      lbUser: (p.getString('ls_lb_username') ?? '').trim(),
      lbToken: (p.getString('ls_lb_token') ?? '').trim(),
    );
  }

  static Future<bool> canMerge() async {
    final a = await accounts();
    return a.lfmUser.isNotEmpty && a.lbUser.isNotEmpty && a.lbToken.isNotEmpty;
  }

  /// Merge is switched on AND both accounts exist.
  static Future<bool> mergeActive() async => merge && await canMerge();
}
