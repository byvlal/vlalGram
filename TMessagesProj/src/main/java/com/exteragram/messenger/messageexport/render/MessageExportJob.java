/*

 This is the source code of exteraGram for Android.

 We do not and cannot prevent the use of our code,
 but be respectful and credit the original author.

 Copyright @exteraGram, 2022-2026

 Licensed under the GNU GPL v. 3 or later, with the additional terms
 in ADDITIONAL_TERMS.md at the root of the repository.

*/

package com.exteragram.messenger.messageexport.render;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.SystemClock;

import com.exteragram.messenger.messageexport.appearance.MessageExportBackground;
import com.exteragram.messenger.vlalgram.CleanShotConfig;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.DispatchQueue;
import org.telegram.messenger.FileLog;
import org.telegram.ui.ActionBar.Theme;

import java.io.File;
import java.util.ArrayDeque;

final class MessageExportJob {

    interface Callback {
        void onDone(File file);

        void onError(boolean noSpace);
    }

    private static final int STRIP_HEIGHT = 1024;
    private static final int OVERDRAW = 64;
    private static final long CONTENT_WAIT_MS = 8000;
    private static final long CONTENT_RETRY_MS = 50;

    private final MessageExportLayout layout;
    private final MessageExportRenderHost host;
    private final MessageExportBackground background;
    private final MessageExportWatermark watermark;
    private final Theme.ResourcesProvider provider;
    private final Callback callback;
    private final float scale;
    private final int backgroundPeriod;
    private final int outputWidth;
    private final long outputHeight;
    private final int contentWidth;
    private final long contentHeight;
    private final boolean frame;
    private final int framePadding;
    private final int frameRadius;
    private final int frameColor;
    private boolean frameTopWritten;
    private final File file;

    private final DispatchQueue writerQueue = new DispatchQueue("messageExportWriter");
    private final ArrayDeque<Bitmap> freeStrips = new ArrayDeque<>(2);
    private final Bitmap[] strips = new Bitmap[2];

    private int outputTop;
    private int stripsInFlight;
    private MessageExportPngWriter writer;
    private long waitingSince;
    private boolean contentWaitExpired;
    private boolean cancelled;
    private boolean finished;
    private boolean completing;
    private boolean retryScheduled;
    private final Runnable retryRender = this::retryRenderStep;

    MessageExportJob(MessageExportLayout layout, MessageExportRenderHost host, MessageExportBackground background, MessageExportWatermark watermark, Theme.ResourcesProvider provider, int backgroundPeriod, float scale, File file, Callback callback) {
        this.layout = layout;
        this.host = host;
        this.background = background;
        this.watermark = watermark;
        this.provider = provider;
        this.backgroundPeriod = backgroundPeriod;
        this.scale = scale;
        this.file = file;
        this.callback = callback;
        this.contentWidth = Math.max(1, Math.round(layout.width * scale));
        this.contentHeight = Math.max(1, (long) Math.ceil(layout.totalHeight * (double) scale));
        this.frame = CleanShotConfig.isFrame();
        float density = ApplicationLoader.applicationContext.getResources().getDisplayMetrics().density;
        this.framePadding = frame ? Math.max(1, Math.round(18f * density * scale)) : 0;
        this.frameRadius = frame ? Math.max(1, Math.round(20f * density * scale)) : 0;
        this.frameColor = frame ? Theme.getColor(Theme.key_windowBackgroundGray, provider) : 0;
        this.outputWidth = contentWidth + framePadding * 2;
        this.outputHeight = contentHeight + framePadding * 2L;
    }

    void start() {
        if (outputHeight > Integer.MAX_VALUE) {
            fail(new IllegalStateException("Image is too tall: " + outputHeight), false);
            return;
        }
        try {
            int stripHeight = (int) Math.min(STRIP_HEIGHT, contentHeight);
            for (int i = 0; i < strips.length; i++) {
                strips[i] = Bitmap.createBitmap(contentWidth, stripHeight, Bitmap.Config.ARGB_8888);
                freeStrips.add(strips[i]);
            }
        } catch (Throwable e) {
            fail(e, false);
            return;
        }
        int height = (int) outputHeight;
        writerQueue.postRunnable(() -> {
            if (!hasEnoughSpace()) {
                AndroidUtilities.runOnUIThread(() -> fail(new IllegalStateException("Not enough storage"), true));
                return;
            }
            try {
                writer = new MessageExportPngWriter(file, outputWidth, height, background == null || frame);
                AndroidUtilities.runOnUIThread(this::renderStep);
            } catch (Throwable e) {
                AndroidUtilities.runOnUIThread(() -> fail(e, isNoSpace(e)));
            }
        });
    }

    private boolean hasEnoughSpace() {
        File directory = file.getParentFile();
        while (directory != null && !directory.exists()) {
            directory = directory.getParentFile();
        }
        if (directory == null) {
            return true;
        }
        long usable = directory.getUsableSpace();
        return usable <= 0 || usable >= outputWidth * outputHeight / 8;
    }

    void cancel() {
        if (finished) {
            return;
        }
        cancelled = true;
        finished = true;
        AndroidUtilities.cancelRunOnUIThread(retryRender);
        writerQueue.postRunnable(() -> {
            if (writer != null) {
                writer.abort();
                writer = null;
            }
            file.delete();
            writerQueue.recycle();
        });
        releaseStrips();
    }

    private void renderStep() {
        if (cancelled || completing || finished) {
            return;
        }
        if (outputTop >= contentHeight) {
            if (stripsInFlight == 0) {
                complete();
            }
            return;
        }
        Bitmap strip = freeStrips.poll();
        if (strip == null) {
            return;
        }
        int rows = (int) Math.min(strip.getHeight(), contentHeight - outputTop);
        float logicalTop = outputTop / scale;
        float logicalHeight = rows / scale;
        float from = logicalTop - OVERDRAW;
        float to = logicalTop + logicalHeight + OVERDRAW;
        long now = SystemClock.elapsedRealtime();
        for (int i = 0; i < layout.blocks.size(); i++) {
            if (layout.tops[i] + layout.heights[i] < from || layout.tops[i] > to) {
                continue;
            }
            MessageExportListView view = host.obtain(layout.blocks.get(i), layout.width);
            if (!contentWaitExpired && !view.isContentReady()) {
                if (waitingSince == 0) {
                    waitingSince = now;
                }
                if (now - waitingSince < CONTENT_WAIT_MS) {
                    freeStrips.addFirst(strip);
                    if (!retryScheduled) {
                        retryScheduled = true;
                        AndroidUtilities.runOnUIThread(retryRender, CONTENT_RETRY_MS);
                    }
                    return;
                }
                contentWaitExpired = true;
            }
        }
        waitingSince = 0;
        try {
            Canvas canvas = new Canvas(strip);
            canvas.save();
            canvas.scale(scale, scale);
            if (background != null) {
                background.draw(canvas, layout.width, logicalTop, logicalHeight, backgroundPeriod);
            } else {
                strip.eraseColor(0);
            }
            canvas.translate(0, -logicalTop);
            for (int i = 0; i < layout.blocks.size(); i++) {
                if (layout.tops[i] + layout.heights[i] < from || layout.tops[i] > to) {
                    continue;
                }
                MessageExportListView view = host.obtain(layout.blocks.get(i), layout.width);
                canvas.save();
                canvas.translate(0, layout.tops[i]);
                view.setServiceOrigin(layout.tops[i]);
                view.draw(canvas);
                canvas.restore();
            }
            watermark.draw(canvas, layout.width, layout.contentBottom, provider);
            canvas.restore();
            canvas.setBitmap(null);
        } catch (Throwable e) {
            fail(e, false);
            return;
        }
        int contentStartRow = outputTop;
        outputTop += rows;
        stripsInFlight++;
        writerQueue.postRunnable(() -> writeStrip(strip, rows, contentStartRow));
        AndroidUtilities.runOnUIThread(this::renderStep);
    }

    private void retryRenderStep() {
        retryScheduled = false;
        renderStep();
    }


    private void writeFramedStrip(Bitmap strip, int rows, int contentStartRow) throws java.io.IOException {
        if (!frameTopWritten) {
            frameTopWritten = true;
            int[] topRow = new int[outputWidth];
            java.util.Arrays.fill(topRow, frameColor);
            for (int y = 0; y < framePadding; y++) {
                writer.writeRow(topRow);
            }
        }
        int[] contentRow = new int[contentWidth];
        int[] padded = new int[outputWidth];
        for (int y = 0; y < rows; y++) {
            strip.getPixels(contentRow, 0, contentWidth, 0, y, contentWidth, 1);
            java.util.Arrays.fill(padded, frameColor);
            System.arraycopy(contentRow, 0, padded, framePadding, contentWidth);
            applyRoundedCorners(padded, contentStartRow + y);
            writer.writeRow(padded);
        }
    }

    private void applyRoundedCorners(int[] padded, int contentY) {
        int topDist = contentY;
        int bottomDist = (int) (contentHeight - 1 - contentY);
        boolean nearTop = topDist < frameRadius;
        boolean nearBottom = bottomDist < frameRadius;
        if (!nearTop && !nearBottom) {
            return;
        }
        float r = frameRadius;
        for (int x = 0; x < contentWidth; x++) {
            int leftDist = x;
            int rightDist = contentWidth - 1 - x;
            boolean outside = false;
            if (nearTop && topDist < r) {
                float dy = r - topDist - 0.5f;
                if (leftDist < r && distSq(r - leftDist - 0.5f, dy) > r * r) outside = true;
                if (rightDist < r && distSq(r - rightDist - 0.5f, dy) > r * r) outside = true;
            }
            if (nearBottom && bottomDist < r) {
                float dy = r - bottomDist - 0.5f;
                if (leftDist < r && distSq(r - leftDist - 0.5f, dy) > r * r) outside = true;
                if (rightDist < r && distSq(r - rightDist - 0.5f, dy) > r * r) outside = true;
            }
            if (outside) {
                padded[framePadding + x] = frameColor;
            }
        }
    }

    private static float distSq(float dx, float dy) {
        return dx * dx + dy * dy;
    }

    private void writeBottomFrame(MessageExportPngWriter target) throws java.io.IOException {
        if (!frame || target == null) {
            return;
        }
        if (!frameTopWritten) {
            frameTopWritten = true;
            int[] topRow = new int[outputWidth];
            java.util.Arrays.fill(topRow, frameColor);
            for (int y = 0; y < framePadding; y++) {
                target.writeRow(topRow);
            }
        }
        int[] bottomRow = new int[outputWidth];
        java.util.Arrays.fill(bottomRow, frameColor);
        for (int y = 0; y < framePadding; y++) {
            target.writeRow(bottomRow);
        }
    }

    private void writeStrip(Bitmap strip, int rows, int contentStartRow) {
        Throwable error = null;
        try {
            if (writer != null) {
                if (!frame) {
                    int[] row = new int[contentWidth];
                    for (int y = 0; y < rows; y++) {
                        strip.getPixels(row, 0, contentWidth, 0, y, contentWidth, 1);
                        writer.writeRow(row);
                    }
                } else {
                    writeFramedStrip(strip, rows, contentStartRow);
                }
            }
        } catch (Throwable e) {
            error = e;
        }
        Throwable result = error;
        AndroidUtilities.runOnUIThread(() -> {
            stripsInFlight--;
            if (cancelled) {
                return;
            }
            if (result != null) {
                fail(result, isNoSpace(result));
                return;
            }
            freeStrips.add(strip);
            renderStep();
        });
    }

    private void complete() {
        if (completing) {
            return;
        }
        completing = true;
        AndroidUtilities.cancelRunOnUIThread(retryRender);
        writerQueue.postRunnable(() -> {
            Throwable error = null;
            MessageExportPngWriter current = writer;
            writer = null;
            if (current == null) {
                error = new IllegalStateException("Writer is gone");
            } else {
                try {
                    writeBottomFrame(current);
                    current.finish();
                } catch (Throwable e) {
                    error = e;
                    current.abort();
                }
            }
            Throwable result = error;
            AndroidUtilities.runOnUIThread(() -> {
                if (cancelled) {
                    return;
                }
                if (result != null) {
                    fail(result, isNoSpace(result));
                    return;
                }
                finished = true;
                writerQueue.postRunnable(writerQueue::recycle);
                releaseStrips();
                callback.onDone(file);
            });
        });
    }

    private void fail(Throwable error, boolean noSpace) {
        FileLog.e(error);
        if (finished) {
            return;
        }
        cancel();
        callback.onError(noSpace);
    }

    private static boolean isNoSpace(Throwable error) {
        String message = error != null ? error.getMessage() : null;
        return message != null && (message.contains("ENOSPC") || message.contains("No space"));
    }

    private void releaseStrips() {
        freeStrips.clear();
        for (int i = 0; i < strips.length; i++) {
            Bitmap strip = strips[i];
            strips[i] = null;
            if (strip != null && stripsInFlight == 0) {
                strip.recycle();
            }
        }
    }
}
