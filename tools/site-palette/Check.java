import java.lang.reflect.*;
import java.util.*;
import androidx.compose.material3.ColorScheme;
import com.materialkolor.hct.Hct;

public class Check {
  static Method build, oled;
  static int argb(long v){ return (int)(v >>> 32); }
  static long col(int argb){ return ((long)argb & 0xffffffffL) << 32; }
  static double lin(int c){ double s=c/255.0; return s<=0.04045? s/12.92: Math.pow((s+0.055)/1.055,2.4); }
  static double lum(int a){ return 0.2126*lin((a>>16)&255)+0.7152*lin((a>>8)&255)+0.0722*lin(a&255); }
  static double contrast(int a,int b){ double x=lum(a)+0.05,y=lum(b)+0.05; return Math.max(x,y)/Math.min(x,y); }
  static int get(ColorScheme s,String n) throws Exception { return argb((long)ColorScheme.class.getMethod("get"+n+"-0d7_KjU").invoke(s)); }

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
    build = findBuild(k);
    oled = k.getMethod("applyOled", ColorScheme.class, String.class);
    List<String> keys = (List<String>) k.getMethod("getColorHarmonyKeys").invoke(null);
    Method one = k.getMethod("isOneHueHarmony", String.class);
    int[] seeds = {0xFF2E7D32,0xFF1565C0,0xFFD81B60,0xFFFFEB3B,0xFF4A148C,0xFFFF6F00,0xFF00BCD4,0xFF000000,0xFFFFFFFF,0xFF808080};
    String[][] pairs = {{"Primary","PrimaryContainer"},{"Primary","SecondaryContainer"},{"Primary","SurfaceContainerHighest"},{"OnSurfaceVariant","PrimaryContainer"},{"OnSurfaceVariant","SecondaryContainer"},{"OnSurfaceVariant","SurfaceContainerHighest"},{"OnSurface","PrimaryContainer"},{"OnPrimary","Primary"},{"OnPrimaryContainer","PrimaryContainer"},{"OnSecondary","Secondary"},{"OnSecondaryContainer","SecondaryContainer"},
      {"OnTertiary","Tertiary"},{"OnTertiaryContainer","TertiaryContainer"},{"OnSurface","Surface"},{"OnSurface","SurfaceContainerHighest"},
      {"OnSurfaceVariant","Surface"},{"OnSurfaceVariant","SurfaceContainer"},{"Primary","Surface"},{"Primary","SurfaceContainerHigh"},{"Primary","SurfaceContainerLow"}};
    int bad=0;
    for (int sd: seeds) for (String h: keys) for (String mode: new String[]{"light","dark","oled"}) {
      boolean dark = !mode.equals("light");
      ColorScheme s = build(build, sd, dark, h);
      if (mode.equals("oled")) s = (ColorScheme) oled.invoke(null, s, h);
      for (String[] p: pairs) {
        double c = contrast(get(s,p[0]), get(s,p[1]));
        double need = p[0].equals("Primary") ? 3.0 : 4.5;
        if (c < need) { bad++; System.out.printf("LOW %08X %-10s %-5s %s/%s = %.2f%n", sd, h, mode, p[0], p[1], c); }
      }
      if ((boolean) one.invoke(null, h) && !mode.equals("oled")) {
        double ref = Hct.Companion.fromInt(get(s,"Primary")).getHue();
        for (String r: new String[]{"Secondary","SecondaryContainer","Tertiary","TertiaryContainer","InversePrimary","SurfaceContainerHighest"}) {
          Hct x = Hct.Companion.fromInt(get(s,r));
          if (x.getChroma() < 6) continue;
          double d = Math.abs(((x.getHue()-ref+540)%360)-180);
          if (d > 20) { bad++; System.out.printf("HUE %08X %s %s %s off %.0f%n", sd, h, mode, r, d); }
        }
      }
    }
    // distinctness (green, light)
    Map<String,int[]> m = new LinkedHashMap<>();
    for (String h: keys) { ColorScheme s=build(build,0xFF2E7D32,false,h); m.put(h,new int[]{get(s,"Primary"),get(s,"SecondaryContainer"),get(s,"Tertiary"),get(s,"SurfaceContainer")}); 
      System.out.printf("%-10s P=%06X SC=%06X T=%06X SurfC=%06X%n", h, m.get(h)[0]&0xffffff, m.get(h)[1]&0xffffff, m.get(h)[2]&0xffffff, m.get(h)[3]&0xffffff); }
    System.out.println("problems: "+bad);
  }
}
