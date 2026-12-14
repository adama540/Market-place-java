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
 * Pool de connexions écrit à la main (BlockingQueue). close() sur la connexion empruntée la remet dans le pool :
 * le try-with-resources fonctionne donc normalement. Mode « sansPool » (mesures) : une connexion ouverte puis
 * fermée à chaque emprunt, pour comparer avec le pool.
 */
public final class ConnectionPool {
    private static ConnectionPool instance;

    private final BlockingQueue<Connection> libres;
    private final int taille;
    private final boolean sansPool;
    private final String url, user, password;

    public ConnectionPool(String url, String user, String password, int taille) throws SQLException {
        this(url, user, password, taille, false);
    }

    public ConnectionPool(String url, String user, String password, int taille, boolean sansPool) throws SQLException {
        this.url = url; this.user = user; this.password = password;
        this.taille = taille;
        this.sansPool = sansPool;
        this.libres = new ArrayBlockingQueue<>(Math.max(taille, 1));
        if (sansPool) {
            ouvrir().close();   // vérifie que la base répond
        } else {
            for (int i = 0; i < taille; i++) libres.add(ouvrir());
        }
    }

    private Connection ouvrir() throws SQLException {
        Connection c = DriverManager.getConnection(url, user, password);
        // READ COMMITTED : chaque requête voit les dernières données validées (pas de photo périmée dans une
        // transaction) et InnoDB pose moins de verrous de plage, donc moins de deadlocks.
        c.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
        return c;
    }

    /** Instance partagée construite depuis config.properties (pool.taille, pool.actif). */
    public static synchronized ConnectionPool get() throws SQLException {
        if (instance == null) {
            boolean actif = !"false".equalsIgnoreCase(String.valueOf(Config.get("pool.actif")).trim());
            instance = new ConnectionPool(Config.get("db.url"), Config.get("db.user"),
                    Config.get("db.password"), Config.getInt("pool.taille"), !actif);
        }
        return instance;
    }

    public int taille() { return taille; }
    public boolean isSansPool() { return sansPool; }

    public Connection emprunter() throws SQLException {
        try {
            Connection reelle = sansPool ? ouvrir() : libres.poll(10, TimeUnit.SECONDS);
            if (reelle == null) throw new SQLException("Pool épuisé : aucune connexion disponible");
            AtomicBoolean rendue = new AtomicBoolean(false);
            InvocationHandler h = (proxy, m, args) -> {
                if (m.getName().equals("close")) {
                    if (rendue.compareAndSet(false, true)) {
                        if (sansPool) {
                            reelle.close();
                        } else {
                            try {
                                if (!reelle.getAutoCommit()) { reelle.rollback(); reelle.setAutoCommit(true); }
                            } finally {
                                libres.offer(reelle);
                            }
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
