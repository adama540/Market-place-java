package sn.isep.marche.util;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Pool de connexions écrit à la main (BlockingQueue). close() sur la connexion empruntée
 * la remet dans le pool : le try-with-resources fonctionne donc normalement.
 */
public final class ConnectionPool {
    private static ConnectionPool instance;

    private final BlockingQueue<Connection> libres;
    private final int taille;

    public ConnectionPool(String url, String user, String password, int taille) throws SQLException {
        this.taille = taille;
        this.libres = new ArrayBlockingQueue<>(taille);
        for (int i = 0; i < taille; i++) {
            Connection c = DriverManager.getConnection(url, user, password);
            // READ COMMITTED : chaque requête voit les dernières données validées (pas de photo périmée dans une
            // transaction) et InnoDB pose moins de verrous de plage, donc moins de deadlocks.
            c.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
            libres.add(c);
        }
    }

    /** Instance partagée construite depuis config.properties. */
    public static synchronized ConnectionPool get() throws SQLException {
        if (instance == null) {
            instance = new ConnectionPool(Config.get("db.url"), Config.get("db.user"),
                    Config.get("db.password"), Config.getInt("pool.taille"));
        }
        return instance;
    }

    public int taille() { return taille; }

    public Connection emprunter() throws SQLException {
        try {
            Connection reelle = libres.poll(10, TimeUnit.SECONDS);
            if (reelle == null) throw new SQLException("Pool épuisé : aucune connexion disponible");
            AtomicBoolean rendue = new AtomicBoolean(false);
            InvocationHandler h = (proxy, m, args) -> {
                if (m.getName().equals("close")) {
                    if (rendue.compareAndSet(false, true)) {
                        try {
                            if (!reelle.getAutoCommit()) { reelle.rollback(); reelle.setAutoCommit(true); }
                        } finally {
                            libres.offer(reelle);
                        }
                    }
                    return null;
                }
                if (m.getName().equals("isClosed")) return rendue.get();
                try {
                    return m.invoke(reelle, args);
                } catch (InvocationTargetException e) {
                    throw e.getCause();
                }
            };
            return (Connection) Proxy.newProxyInstance(Connection.class.getClassLoader(),
                    new Class<?>[]{Connection.class}, h);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new SQLException("Interrompu en attendant une connexion", e);
        }
    }

    public synchronized void fermer() {
        for (Connection c : libres) {
            try { c.close(); } catch (SQLException ignored) { }
        }
        libres.clear();
        instance = null;
    }
}
