package cn.xiaoying.tools;

import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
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

  static class Backdrop extends View {
    Paint p = new Paint(3);

    Backdrop(Context c) {
      super(c);
    }

    void glow(Canvas c, float x, float y, float r, int col) {
      p.setShader(new RadialGradient(x, y, r, col, col & 0xffffff, Shader.TileMode.CLAMP));
      c.drawPaint(p);
    }

    protected void onDraw(Canvas c) {
      float w = getWidth(), h = getHeight();
      c.drawColor(0xff091122);
      glow(c, w * .95f, h * .04f, w * .98f, 0x995560d8);
      glow(c, w * .05f, h * .39f, w * .79f, 0x6534acb5);
      glow(c, w * .88f, h * .83f, w * .95f, 0x674b3f99);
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
              yes ? 0xffa3f7eb : 0x19ffffff,
              yes ? 0xff9cbeff : 0x0bffffff,
              yes ? 0xffd7fff9 : 0x34ffffff));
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
