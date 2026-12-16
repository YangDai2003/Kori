package org.yangdai.kori.presentation.component.note.markdown;

import javafx.application.Platform;
import javafx.concurrent.Worker;
import javafx.embed.swing.JFXPanel;
import javafx.print.PrinterJob;
import javafx.scene.Scene;
import javafx.scene.web.WebView;

import java.awt.Color;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;

public final class JavaFxMarkdownView extends JFXPanel {

    public interface Listener {
        void onSucceeded();

        void onFailed();

        void onExternalLink(String url);
    }

    private final Listener listener;
    private volatile WebView webView;
    private boolean mouseEventEnabled = true;
    private volatile String content = "";

    public JavaFxMarkdownView(Listener listener) {
        this.listener = listener;
        Platform.runLater(this::initializeWebView);
    }

    private void initializeWebView() {
        Platform.setImplicitExit(false);

        WebView view = new WebView();
        view.getEngine().setJavaScriptEnabled(true);

        view.getEngine().locationProperty().addListener((observable, oldLocation, newLocation) -> {
            if (newLocation == null || newLocation.equals(oldLocation) || "about:blank".equals(newLocation)) {
                return;
            }
            if (!newLocation.startsWith("http://") && !newLocation.startsWith("https://")) {
                return;
            }
            listener.onExternalLink(newLocation);
            String currentContent = content;
            view.getEngine().loadContent(currentContent, "text/html");
        });

        webView = view;
        setScene(new Scene(view));

        view.getEngine().getLoadWorker().stateProperty().addListener((observable, oldState, newState) -> {
            if (newState == Worker.State.SUCCEEDED) {
                listener.onSucceeded();
            } else if (newState == Worker.State.FAILED) {
                listener.onFailed();
            }
        });

        String pendingContent = content;
        if (pendingContent != null && !pendingContent.isEmpty()) {
            view.getEngine().loadContent(pendingContent, "text/html");
        }
    }

    public void setContent(String html) {
        content = html;
        Platform.runLater(() -> {
            WebView view = webView;
            if (view != null) {
                view.getEngine().loadContent(html, "text/html");
            }
        });
    }

    public void executeScript(String script) {
        Platform.runLater(() -> {
            WebView view = webView;
            if (view != null && view.getEngine().getLoadWorker().getState() == Worker.State.SUCCEEDED) {
                view.getEngine().executeScript(script);
            }
        });
    }

    public void print() {
        Platform.runLater(() -> {
            WebView view = webView;
            if (view == null) {
                return;
            }
            PrinterJob printerJob = PrinterJob.createPrinterJob();
            if (printerJob != null && printerJob.showPrintDialog(view.getScene().getWindow())) {
                view.getEngine().print(printerJob);
                printerJob.endJob();
            }
        });
    }

    public void clear() {
        Platform.runLater(() -> {
            WebView view = webView;
            if (view != null) {
                view.getEngine().load(null);
            }
            setScene(null);
            webView = null;
        });
    }

    public void setHtmlBackground(Color color) {
        setBackground(color);
    }

    public void enableMouseEvents() {
        mouseEventEnabled = true;
    }

    public void disableMouseEvents() {
        mouseEventEnabled = false;
    }

    @Override
    public void processMouseEvent(MouseEvent event) {
        if (mouseEventEnabled) {
            super.processMouseEvent(event);
        } else {
            dispatchToCompose(event);
        }
    }

    @Override
    public void processMouseWheelEvent(MouseWheelEvent event) {
        if (mouseEventEnabled) {
            super.processMouseWheelEvent(event);
        } else {
            dispatchToCompose(event);
        }
    }

    @Override
    public void processMouseMotionEvent(MouseEvent event) {
        if (mouseEventEnabled) {
            super.processMouseMotionEvent(event);
        } else {
            dispatchToCompose(event);
        }
    }

    private void dispatchToCompose(MouseEvent event) {
        if (event.getID() == MouseEvent.MOUSE_ENTERED || event.getID() == MouseEvent.MOUSE_EXITED) {
            return;
        }
        if (getParent() != null) {
            getParent().dispatchEvent(event);
        }
    }
}
