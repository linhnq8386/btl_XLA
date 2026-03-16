package com.example.btlxla;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

public class RectangleDrawView extends View {
    private Paint paint;
    private Rect rectangle;
    private float startX, startY, endX, endY;
    private boolean isDrawing = false;
    private OnRectangleDrawnListener listener;

    public interface OnRectangleDrawnListener {
        void onRectangleDrawn(Rect rectangle);
    }

    public RectangleDrawView(Context context) {
        super(context);
        init();
    }

    public RectangleDrawView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        paint = new Paint();
        paint.setColor(Color.RED);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(5);
        rectangle = new Rect();
    }

    public void setOnRectangleDrawnListener(OnRectangleDrawnListener listener) {
        this.listener = listener;
    }

    public void setDrawingEnabled(boolean enabled) {
        isDrawing = enabled;
        if (!enabled) {
            rectangle.set(0, 0, 0, 0);
            invalidate();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (rectangle.width() > 0 && rectangle.height() > 0) {
            canvas.drawRect(rectangle, paint);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!isDrawing) return super.onTouchEvent(event);

        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
                startX = event.getX();
                startY = event.getY();
                endX = startX;
                endY = startY;
                updateRectangle();
                return true;

            case MotionEvent.ACTION_MOVE:
                endX = event.getX();
                endY = event.getY();
                updateRectangle();
                invalidate();
                return true;

            case MotionEvent.ACTION_UP:
                updateRectangle();
                if (listener != null && rectangle.width() > 0 && rectangle.height() > 0) {
                    listener.onRectangleDrawn(rectangle);
                }
                invalidate();
                return true;
        }
        return super.onTouchEvent(event);
    }

    private void updateRectangle() {
        int left = (int) Math.min(startX, endX);
        int right = (int) Math.max(startX, endX);
        int top = (int) Math.min(startY, endY);
        int bottom = (int) Math.max(startY, endY);
        rectangle.set(left, top, right, bottom);
    }

    public Rect getRectangle() {
        return new Rect(rectangle);
    }
}