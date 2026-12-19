package cn.xiaoying.tools;

import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;

final class Glass {
  static int dp(Context c, float d) {
    return Math.round(d * c.getResources().getDisplayMetrics().density);
  }

  static GradientDrawable panel(Context c, int r, int a, int b, int edge) {
    GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[] {a, b});
    g.setCornerRadius(dp(c, r));
    g.setStroke(Math.max(1, dp(c, .8f)), edge);
    return g;
  }

  /** Thin, translucent frosted sheet: tinted glass, bright hairline and a top sheen. */
  static Drawable silk(Context c, int r) {
    GradientDrawable base =
        new GradientDrawable(
            GradientDrawable.Orientation.TL_BR, new int[] {0x33eaf8ff, 0x2476a3d4, 0x18141f3e});
    base.setCornerRadius(dp(c, r));
    base.setStroke(Math.max(1, dp(c, .8f)), 0x5cffffff);
    GradientDrawable sheen =
        new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM, new int[] {0x24ffffff, 0x00ffffff});
    sheen.setCornerRadius(dp(c, r));
    LayerDrawable layer = new LayerDrawable(new Drawable[] {base, sheen});
    layer.setLayerInset(1, dp(c, 1), dp(c, 1), dp(c, 1), dp(c, 1));
    return layer;
  }

  static class Backdrop extends View {
    static final int N = 126;
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    final float[] bx = new float[N], by = new float[N], vy = new float[N], vr = new float[N];
    final float[] va = new float[N], ph = new float[N], sway = new float[N], tw = new float[N];
    final float[] spin = new float[N];
    final int[] kind = new int[N];
    final long start = SystemClock.uptimeMillis();
    Shader bg;
    Shader[] glows;
    int sw, sh;
    boolean attached, paused;

    Backdrop(Context c) {
      super(c);
      float density = c.getResources().getDisplayMetrics().density;
      java.util.Random r = new java.util.Random(0x5EA501);
      for (int i = 0; i < N; i++) {
        bx[i] = r.nextFloat();
        by[i] = r.nextFloat();
        int k = i < 52 ? 0 : i < 108 ? 1 : 2;
        kind[i] = k;
        if (k == 0) {
          vr[i] = (1.0f + r.nextFloat() * 1.7f) * density;
          vy[i] = .018f + .024f * r.nextFloat();
          va[i] = 70 + 50 * r.nextFloat();
          sway[i] = .006f + .012f * r.nextFloat();
          tw[i] = .9f + 1.7f * r.nextFloat();
        } else if (k == 1) {
          vr[i] = (2.3f + r.nextFloat() * 2.8f) * density;
          vy[i] = .040f + .030f * r.nextFloat();
          va[i] = 90 + 65 * r.nextFloat();
          sway[i] = .012f + .018f * r.nextFloat();
          tw[i] = .7f + 1.3f * r.nextFloat();
        } else {
          vr[i] = (5.5f + r.nextFloat() * 7.5f) * density;
          vy[i] = .060f + .040f * r.nextFloat();
          va[i] = 28 + 30 * r.nextFloat();
          sway[i] = .018f + .022f * r.nextFloat();
          tw[i] = .5f + .8f * r.nextFloat();
        }
        ph[i] = r.nextFloat() * (float) Math.PI * 2;
        spin[i] =
            (kind[i] == 1 ? 7f + 7f * r.nextFloat() : kind[i] == 2 ? 10f + 10f * r.nextFloat() : 0)
                * (r.nextBoolean() ? 1 : -1);
      }
    }

    void ensureShaders(int w, int h) {
      if (bg != null && w == sw && h == sh) return;
      sw = w;
      sh = h;
      bg =
          new LinearGradient(
              0,
              0,
              0,
              h,
              new int[] {0xff050b1a, 0xff0c2038, 0xff111026},
              null,
              Shader.TileMode.CLAMP);
      glows =
          new Shader[] {
            new RadialGradient(
                w * .92f, h * .06f, w * .95f, 0x8a5b5ad9, 0x005b5ad9, Shader.TileMode.CLAMP),
            new RadialGradient(
                w * .05f, h * .42f, w * .78f, 0x5035bcc4, 0x0035bcc4, Shader.TileMode.CLAMP),
            new RadialGradient(
                w * .82f, h * .88f, w * .90f, 0x553d3b98, 0x003d3b98, Shader.TileMode.CLAMP)
          };
    }

    protected void onSizeChanged(int w, int h, int ow, int oh) {
      super.onSizeChanged(w, h, ow, oh);
      sw = sh = 0;
      ensureShaders(w, h);
    }

    protected void onDraw(Canvas c) {
      float w = getWidth(), h = getHeight();
      if (w <= 0 || h <= 0) return;
      ensureShaders((int) w, (int) h);
      p.setShader(bg);
      c.drawRect(0, 0, w, h, p);
      if (glows != null) {
        for (Shader s : glows) {
          p.setShader(s);
          c.drawPaint(p);
        }
      }
      p.setShader(null);
      float t = (SystemClock.uptimeMillis() - start) / 1000f;
      for (int i = 0; i < N; i++) {
        float y = (((by[i] + vy[i] * t) % 1.16f) - .08f) * h;
        float x = bx[i] + (float) Math.sin(t * tw[i] + ph[i]) * sway[i] + t * .004f;
        x = (x - (float) Math.floor(x)) * w;
        float r = vr[i] * (float) (0.85 + 0.15 * Math.sin(t * 0.9 + ph[i]));
        int alpha = (int) (va[i] * (0.72 + 0.28 * Math.sin(t * 1.2 + ph[i] * 2)));
        alpha = Math.max(0, Math.min(255, alpha));
        p.setStyle(Paint.Style.FILL);
        if (kind[i] == 0) {
          p.setColor(((alpha / 3) << 24) | 0x00d6e8ff);
          c.drawCircle(x, y, r * 1.7f, p);
          p.setColor((alpha << 24) | 0x00e8f4ff);
          c.drawCircle(x, y, r * .55f, p);
          continue;
        }
        int halo = kind[i] == 2 ? alpha / 3 : alpha / 4;
        p.setColor((halo << 24) | 0x00d6e8ff);
        c.drawCircle(x, y, r * (kind[i] == 2 ? 1.9f : 1.45f), p);
        c.save();
        c.translate(x, y);
        c.rotate((t * spin[i] + ph[i] * 57.29578f) % 360f);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeWidth(Math.max(1.1f, r * .13f));
        p.setColor((alpha << 24) | 0x00e8f4ff);
        for (int j = 0; j < 6; j++) {
          c.drawLine(0, 0, 0, -r, p);
          c.drawLine(0, -r * .55f, r * .29f, -r * .79f, p);
          c.drawLine(0, -r * .55f, -r * .29f, -r * .79f, p);
          c.rotate(60);
        }
        c.restore();
        p.setStyle(Paint.Style.FILL);
        if (kind[i] == 2) {
          p.setColor((Math.min(170, alpha + 60) << 24) | 0x00ffffff);
          c.drawCircle(x, y, r * .17f, p);
        }
      }
      if (attached && !paused) postInvalidateDelayed(33);
    }

    void setPaused(boolean value) {
      paused = value;
      if (!paused) postInvalidateOnAnimation();
    }

    protected void onAttachedToWindow() {
      super.onAttachedToWindow();
      attached = true;
      postInvalidateOnAnimation();
    }

    protected void onDetachedFromWindow() {
      attached = false;
      super.onDetachedFromWindow();
    }
  }

  static class Button extends TextView {
    Paint p = new Paint(3);
    long start = -6000;
    boolean chosen;
    int r;

    Button(Context c, String label, int radius) {
      super(c);
      r = dp(c, radius);
      setText(label);
      setTextSize(14);
      setGravity(Gravity.CENTER);
      setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
      setClickable(true);
      setFocusable(true);
      setPadding(4, 0, 4, 0);
      style(false);
    }

    void style(boolean yes) {
      chosen = yes;
      setSelected(yes);
      setBackground(
          panel(
              getContext(),
              Math.round(r / getResources().getDisplayMetrics().density),
              yes ? 0xe6a3f7eb : 0x2bffffff,
              yes ? 0xd99cbeff : 0x14ffffff,
              yes ? 0xf2ffffff : 0x52ffffff));
      setTextColor(yes ? 0xff12273b : 0xffeaf5ff);
    }

    public boolean onTouchEvent(MotionEvent e) {
      int a = e.getActionMasked();
      if (a == 0) {
        start = android.os.SystemClock.uptimeMillis();
        performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        animate().scaleX(.956f).scaleY(.956f).setDuration(75).start();
        invalidate();
      }
      if (a == 1 || a == 3) animate().scaleX(1).scaleY(1).setDuration(155).start();
      return super.onTouchEvent(e);
    }

    protected void onDraw(Canvas c) {
      float t = (android.os.SystemClock.uptimeMillis() - start) / 580f;
      int w = getWidth(), h = getHeight();
      if (t < 1 && w > 0) {
        float x = w * (2 * t - .5f);
        p.setShader(
            new LinearGradient(
                x - w * .46f,
                h,
                x + w * .46f,
                0,
                new int[] {0x00cfffff, 0xb396fff2, 0x00deffff},
                null,
                Shader.TileMode.CLAMP));
        p.setAlpha((int) (255 * (1 - t)));
        c.drawRoundRect(0, 0, w, h, r, r, p);
        p.setShader(null);
        p.setColor(0xff98fffb);
        p.setAlpha((int) (255 * (1 - t)));
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(dp(getContext(), 1.5f));
        c.drawRoundRect(2, 2, w - 2, h - 2, r, r, p);
        p.setStyle(Paint.Style.FILL);
        postInvalidateOnAnimation();
      }
      super.onDraw(c);
    }
  }

  static class Wave extends View {
    Paint p = new Paint(3);

    Wave(Context c) {
      super(c);
    }

    protected void onDraw(Canvas c) {
      float w = getWidth(), h = getHeight();
      p.setShader(new LinearGradient(0, 0, w, 0, 0xff7df8e2, 0xffc4acff, Shader.TileMode.CLAMP));
      p.setStrokeCap(Paint.Cap.ROUND);
      p.setStrokeWidth(w / 40);
      for (int i = 0; i < 25; i++) {
        float f = i / 24f,
            x = w * (.04f + .92f * f),
            y = (float) ((.12 + .8 * Math.pow(Math.sin(f * 7), 2)) * h * .43);
        c.drawLine(x, h / 2 - y, x, h / 2 + y, p);
      }
    }
  }
}
