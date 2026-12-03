package app.binnacle;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.MotionEvent;
import android.view.View;

/**
 * The phone-notification banner (PhoneAlerts, owner OK 3 Dec 2026): a card along the top of the
 * centre window, over the dash, CarPlay and the camera. "Messages · Sam", plus the message itself
 * only in Park (owner: no reading while driving). Goes after DashApp.PHONE_ALERT_MS, when the
 * phone says it was read, or on a tap. Touches outside the card fall through to what's below.
 */
final class AlertBanner extends View {
    private final DashApp app;
    private final Paint card = new Paint(Paint.ANTI_ALIAS_FLAG), edge = new Paint(Paint.ANTI_ALIAS_FLAG),
            dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint head = new TextPaint(Paint.ANTI_ALIAS_FLAG), body = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private float scale = 1;

    AlertBanner(Context c, DashApp app) {
        super(c);
        this.app = app;
        edge.setStyle(Paint.Style.STROKE);
        edge.setStrokeWidth(1.5f);
        head.setTypeface(Style.BODY_BOLD);
        body.setTypeface(Style.BODY);
    }

    @Override protected void onDraw(Canvas c) {
        PhoneAlert a = app.phoneAlert();
        if (a == null) return;
        boolean parked = app.car.gear == CarState.GEAR_P && app.car.speedKmh() < 1;
        boolean showText = parked && !a.message.isEmpty() && !a.missedCall;
        scale = getHeight() / Style.DESIGN_H;
        float w = getWidth() / scale, cw = Math.min(w - 28 - 80, 760), h = showText ? 104 : 66;
        box.set((w - cw) / 2, 30, (w + cw) / 2, 30 + h);
        card.setColor(Style.PANEL);
        card.setAlpha(245);
        edge.setColor(Style.LINE);
        dot.setColor(a.missedCall ? Style.BAD : Style.ACCENT);
        head.setColor(Style.FG);
        body.setColor(Style.MUTED);
        Style.size(head, 24);
        Style.size(body, 21);

        c.save();
        c.scale(scale, scale);
        c.drawRoundRect(box, 22, 22, card);
        c.drawRoundRect(box, 22, 22, edge);
        float x = box.left + 26, textW = box.right - 24 - (x + 22);
        c.drawCircle(x + 6, box.top + 33, 7, dot);
        String who = a.sender.isEmpty() ? "New message" : a.sender;
        String line = a.missedCall ? "Missed call · " + who : (a.app.isEmpty() ? who : a.app + " · " + who);
        c.drawText(TextUtils.ellipsize(line, head, textW, TextUtils.TruncateAt.END).toString(), x + 22, box.top + 42, head);
        if (showText) {
            String msg = a.message.replace('\n', ' ');
            c.drawText(TextUtils.ellipsize(msg, body, textW, TextUtils.TruncateAt.END).toString(), x + 22, box.top + 80, body);
        }
        c.restore();
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (app.phoneAlert() == null) return false;
        boolean on = box.contains(e.getX() / scale, e.getY() / scale);
        if (!on) return false;
        if (e.getAction() == MotionEvent.ACTION_UP) {
            app.dismissPhoneAlert();
            performClick();
        }
        return true;
    }

    @Override public boolean performClick() { return super.performClick(); }
}
