import java.lang.reflect.*;
import java.util.*;
import java.io.*;
import androidx.compose.material3.ColorScheme;
import com.materialkolor.hct.Hct;

/** Writes site/js/palette-data.js: the app's own colour schemes, every 10 degrees of hue. */
public class Gen {
  static int argb(long v){ return (int)(v >>> 32); }
  static long col(int argb){ return ((long)argb & 0xffffffffL) << 32; }

  /** The app's scheme builder, found by name: Kotlin mangles it and the suffix changes with the signature. */
  static Method findBuild(Class<?> k) {
    Method best = null;
    for (Method m : k.getMethods()) {
      if (!m.getName().startsWith("buildAppScheme")) continue;
      Class<?>[] p = m.getParameterTypes();
      if (p.length < 3 || p[0] != long.class || p[1] != boolean.class || p[2] != String.class) continue;
      if (best == null || p.length < best.getParameterTypes().length) best = m;
    }
    if (best == null) throw new IllegalStateException("buildAppScheme not found");
    return best;
  }

  /** Calls it with the picture flag off, whatever extra arguments it has grown. */
  static ColorScheme build(Method m, int argb, boolean dark, String harmony) throws Exception {
    Class<?>[] p = m.getParameterTypes();
    Object[] args = new Object[p.length];
    args[0] = ((long) argb & 0xffffffffL) << 32;
    args[1] = dark;
    args[2] = harmony;
    for (int i = 3; i < p.length; i++) args[i] = p[i] == boolean.class ? Boolean.FALSE : null;
    return (ColorScheme) m.invoke(null, args);
  }

  public static void main(String[] a) throws Exception {
    Class<?> k = Class.forName("com.sanobld.laststats.ui.theme.ColorKt");
    Method build = findBuild(k);
    String[] roles = {"Primary","OnPrimary","PrimaryContainer","OnPrimaryContainer","Secondary","OnSecondary","SecondaryContainer","OnSecondaryContainer",
      "Tertiary","OnTertiary","TertiaryContainer","OnTertiaryContainer","Background","OnBackground","Surface","OnSurface","OnSurfaceVariant","Outline","OutlineVariant",
      "SurfaceContainerLowest","SurfaceContainerLow","SurfaceContainer","SurfaceContainerHigh","SurfaceContainerHighest","Error","OnError","ErrorContainer","OnErrorContainer","InversePrimary"};
    String[] styles = {"mono","tinted","vivid","classic","expressive"};
    StringBuilder sb = new StringBuilder();
    sb.append("// Generated from the app's colour code (buildAppScheme in shared/.../ui/theme/Color.kt), do not edit.\n");
    sb.append("// Regenerate with tools/site-palette (see its README). One scheme every 10 degrees of hue.\n");
    sb.append("window.LS_PALETTE={roles:[");
    for (int i=0;i<roles.length;i++){ String r=roles[i].replaceAll("([a-z])([A-Z])","$1-$2").toLowerCase(); sb.append(i>0?",":"").append('"').append(r).append('"'); }
    sb.append("],step:10,s:{");
    for (int si=0;si<styles.length;si++){
      sb.append(si>0?",":"").append(styles[si]).append(":{");
      for (int m=0;m<2;m++){
        boolean dark = m==1;
        sb.append(m>0?",":"").append(dark?"dark":"light").append(":[");
        for (int h=0;h<360;h+=10){
          int seed = Hct.Companion.from(h, 48, 50).toInt();
          ColorScheme s = build(build, seed, dark, styles[si]);
          sb.append(h>0?",":"").append('"');
          for (String r: roles) sb.append(String.format("%06x", argb((long)ColorScheme.class.getMethod("get"+r+"-0d7_KjU").invoke(s)) & 0xffffff));
          sb.append('"');
        }
        sb.append("]");
      }
      sb.append("}");
    }
    sb.append("}};\n");
    try (Writer w = new OutputStreamWriter(new FileOutputStream(a[0]), "UTF-8")) { w.write(sb.toString()); }
    System.out.println("bytes " + sb.length());
  }
}
