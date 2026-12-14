package sn.isep.marche.util;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

/** Cache en mémoire écrit à la main : ConcurrentHashMap + durée de vie (TTL) + éviction simple si trop plein. */
public final class CacheTtl {
    private record Entree(Object valeur, long expireNs) {}

    private final ConcurrentHashMap<String, Entree> map = new ConcurrentHashMap<>();
    private final long dureeNs;
    private final int tailleMax;
    private final AtomicLong succes = new AtomicLong();
    private final AtomicLong echecs = new AtomicLong();

    public CacheTtl(long dureeSecondes, int tailleMax) {
        this.dureeNs = dureeSecondes * 1_000_000_000L;
        this.tailleMax = tailleMax;
    }

    @SuppressWarnings("unchecked")
    public <T> T get(String cle, Supplier<T> chargeur) {
        if (!CacheCatalogue.isActif()) return chargeur.get();
        long maintenant = System.nanoTime();
        Entree e = map.get(cle);
        if (e != null && maintenant < e.expireNs()) { succes.incrementAndGet(); return (T) e.valeur(); }
        echecs.incrementAndGet();
        T valeur = chargeur.get();
        if (map.size() >= tailleMax) map.clear();
        map.put(cle, new Entree(valeur, maintenant + dureeNs));
        return valeur;
    }

    public void vider() { map.clear(); }
    public long succes() { return succes.get(); }
    public long echecs() { return echecs.get(); }
}
