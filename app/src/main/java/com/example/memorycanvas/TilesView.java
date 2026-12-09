package com.example.memorycanvas;

import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.AsyncTask;
import android.util.AttributeSet;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;

import java.util.ArrayList;
import java.util.Collections;

class Card {
    int id;          // номер картинки: у пары он одинаковый
    int index;       // позиция в сетке
    Bitmap face, back;
    RectF rect = new RectF();
    boolean isOpen = false;
    Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);

    Card(int id, int index, Bitmap face, Bitmap back) {
        this.id = id;
        this.index = index;
        this.face = face;
        this.back = back;
    }

    void draw(Canvas c) {
        c.drawBitmap(isOpen ? face : back, null, rect, p);
    }

    boolean contains(float x, float y) {
        return rect.contains(x, y);
    }
}

public class TilesView extends View {
    final int PAUSE_LENGTH = 1; // пауза в секундах
    final int COLS = 4;         // столбцов в сетке
    final int MARGIN = 12;      // отступ вокруг карты, px

    // 4 туза + король и дама треф = 6 пар = 12 карт
    final int[] PICS = {
            R.drawable.ace_c, R.drawable.ace_d, R.drawable.ace_h,
            R.drawable.ace_s, R.drawable.king_c, R.drawable.queen_c
    };

    boolean isOnPauseNow = false;
    int openedCard = 0;
    Card firstCard, secondCard;
    PauseTask pauseTask;

    ArrayList<Card> cards = new ArrayList<>();
    Bitmap[] faces;
    Bitmap backBitmap;
    float ratio = 1.4f; // высота / ширина карты, уточняется по back.png

    int width, height;

    public TilesView(Context context) {
        super(context);
        init();
    }

    public TilesView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        faces = new Bitmap[PICS.length];
        for (int i = 0; i < PICS.length; i++) {
            faces[i] = BitmapFactory.decodeResource(getResources(), PICS[i]);
        }
        backBitmap = BitmapFactory.decodeResource(getResources(), R.drawable.back);
        ratio = (float) backBitmap.getHeight() / backBitmap.getWidth();
        newGame();
    }

    // расставляем карты по сетке под текущий размер экрана
    private void layoutCards() {
        if (width == 0 || height == 0 || cards.isEmpty()) return;
        int total = PICS.length * 2;
        int rows = (total + COLS - 1) / COLS;
        float cellW = (float) width / COLS;
        float cellH = (float) height / rows;
        float w = Math.min(cellW - 2 * MARGIN, (cellH - 2 * MARGIN) / ratio);
        float h = w * ratio;
        for (Card c : cards) {
            float cx = (c.index % COLS) * cellW + cellW / 2;
            float cy = (c.index / COLS) * cellH + cellH / 2;
            c.rect.set(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2);
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        width = w;
        height = h;
        layoutCards();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        for (Card c : cards) {
            c.draw(canvas);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_DOWN && !isOnPauseNow) {
            float x = event.getX();
            float y = event.getY();
            for (Card c : cards) {
                if (!c.isOpen && c.contains(x, y)) {
                    c.isOpen = true;
                    openedCard++;
                    if (openedCard == 1) {
                        firstCard = c;
                        invalidate();
                    } else {
                        secondCard = c;
                        isOnPauseNow = true;
                        invalidate();
                        pauseTask = new PauseTask();
                        pauseTask.execute(PAUSE_LENGTH);
                    }
                    return true;
                }
            }
        }
        return true;
    }

    public void newGame() {
        // если во время паузы нажали «Играть» - отменяем старую задачу
        if (pauseTask != null) {
            pauseTask.cancel(true);
            pauseTask = null;
        }
        isOnPauseNow = false;
        openedCard = 0;
        firstCard = null;
        secondCard = null;

        // каждая картинка по два раза, затем случайное перемешивание
        ArrayList<Integer> ids = new ArrayList<>();
        for (int i = 0; i < PICS.length; i++) {
            ids.add(i);
            ids.add(i);
        }
        Collections.shuffle(ids);

        cards.clear();
        for (int i = 0; i < ids.size(); i++) {
            int id = ids.get(i);
            cards.add(new Card(id, i, faces[id], backBitmap));
        }
        layoutCards();
        invalidate();
    }

    private void showWinMessage() {
        new AlertDialog.Builder(getContext())
                .setTitle("Победа!")
                .setMessage("Вы нашли все пары")
                .setCancelable(false)
                .setPositiveButton("Играть снова", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        newGame();
                    }
                })
                .show();
    }

    class PauseTask extends AsyncTask<Integer, Void, Void> {
        @Override
        protected Void doInBackground(Integer... integers) {
            Log.d("mytag", "Pause started");
            try {
                Thread.sleep(integers[0] * 1000);
            } catch (InterruptedException e) {
            }
            Log.d("mytag", "Pause finished");
            return null;
        }

        @Override
        protected void onPostExecute(Void aVoid) {
            if (firstCard != null && secondCard != null) {
                if (firstCard.id == secondCard.id) {
                    // угадали - карты исчезают
                    cards.remove(firstCard);
                    cards.remove(secondCard);
                } else {
                    // не угадали - переворачиваем обратно
                    firstCard.isOpen = false;
                    secondCard.isOpen = false;
                }
            }
            firstCard = null;
            secondCard = null;
            openedCard = 0;
            isOnPauseNow = false;
            invalidate();

            if (cards.isEmpty()) {
                showWinMessage();
            }
        }
    }
}