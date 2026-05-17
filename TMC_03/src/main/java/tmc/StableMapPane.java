package tmc;

import org.geotools.map.MapContent;
import org.geotools.swing.JMapPane;

import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;

class StableMapPane extends JMapPane {

    private Graphics2D safeBaseGraphics;

    StableMapPane() {
        super();
    }

    StableMapPane(MapContent content) {
        super(content);
    }

    @Override
    protected void drawLayers(boolean createNewImage) {
        drawingLock.lock();
        try {
            if (mapContent == null
                    || mapContent.getViewport().isEmpty()
                    || !acceptRepaintRequests.get()) {
                return;
            }

            var r = getVisibleRect();
            if (r.width <= 0 || r.height <= 0) return;

            var needNew = baseImage == null
                    || createNewImage
                    || baseImage.getWidth() != r.width
                    || baseImage.getHeight() != r.height;

            if (needNew) {
                baseImage = new BufferedImage(r.width, r.height, BufferedImage.TYPE_INT_ARGB);
                safeBaseGraphics = baseImage.createGraphics();
                safeBaseGraphics.setBackground(getBackground());
                safeBaseGraphics.clearRect(0, 0, r.width, r.height);
                clearLabelCache.set(true);
            } else {
                safeBaseGraphics.setBackground(getBackground());
                safeBaseGraphics.clearRect(0, 0, r.width, r.height);
            }

            if (!mapContent.layers().isEmpty()) {
                getRenderingExecutor().submit(
                        mapContent, getRenderer(), safeBaseGraphics, this);
            }
        } finally {
            drawingLock.unlock();
        }
    }
}
