package com.vnlauncher.ui;

import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.scene.control.ScrollPane;
import javafx.scene.input.ScrollEvent;
import javafx.util.Duration;

final class BetterScroll {
    private double endOfScroll;
    private Timeline timeline = new Timeline();

    static void install (ScrollPane pane) {
        BetterScroll scroll = new BetterScroll();
        pane.contentProperty().subscribe(content -> {
            if (content != null) {
                content.addEventHandler(ScrollEvent.SCROLL, event -> {
                    double where;
                    double hidden = pane.getContent().getLayoutBounds().getHeight() -
                            pane.getViewportBounds().getHeight();

                    if (hidden <= 0 || event.getDeltaY() == 0) {
                        return;
                    }

                    if (scroll.timeline.getStatus() == Timeline.Status.RUNNING) {
                        where = scroll.endOfScroll;
                    } else {
                        where = pane.getVvalue();
                    }

                    scroll.endOfScroll = Math.clamp(where - event.getDeltaY() * 2 / hidden, 0, 1);

                    if (scroll.endOfScroll == pane.getVvalue()) {
                        return;
                    }

                    KeyValue value = new KeyValue(pane.vvalueProperty(), scroll.endOfScroll);
                    KeyFrame frame = new KeyFrame(Duration.millis(200), value);
                    scroll.timeline.stop();
                    scroll.timeline = new Timeline(frame);
                    scroll.timeline.play();

                    event.consume();
                });

            }
        });
    }
}

