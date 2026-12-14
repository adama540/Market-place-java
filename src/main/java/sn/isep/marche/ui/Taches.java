package sn.isep.marche.ui;

import javax.swing.*;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Window;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;

/** Tout traitement long (base de données, impression) s'exécute hors du thread graphique : l'écran ne se fige jamais. */
public final class Taches {
    private Taches() {}

    public static <T> void executer(Component parent, Callable<T> travail, Consumer<T> succes) {
        executer(parent, travail, succes, e -> Dialogues.erreur(parent, e));
    }

    public static <T> void executer(Component parent, Callable<T> travail, Consumer<T> succes, Consumer<Throwable> erreur) {
        Window fenetre = parent instanceof Window w ? w : (parent == null ? null : SwingUtilities.getWindowAncestor(parent));
        if (fenetre != null) fenetre.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        new SwingWorker<T, Void>() {
            @Override protected T doInBackground() throws Exception { return travail.call(); }

            @Override protected void done() {
                if (fenetre != null) fenetre.setCursor(Cursor.getDefaultCursor());
                try {
                    succes.accept(get());
                } catch (ExecutionException e) {
                    erreur.accept(e.getCause() != null ? e.getCause() : e);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (RuntimeException e) {
                    erreur.accept(e);
                }
            }
        }.execute();
    }

    public static void lancer(Component parent, Runnable travail, Runnable apres) {
        executer(parent, () -> { travail.run(); return Boolean.TRUE; }, r -> apres.run());
    }
}
