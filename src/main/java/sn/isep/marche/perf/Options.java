package sn.isep.marche.perf;

/** Lecture des options « --nom=valeur » en ligne de commande. */
final class Options {
    private Options() {}

    static String texte(String[] args, String nom, String defaut) {
        String prefixe = "--" + nom + "=";
        for (String a : args) if (a.startsWith(prefixe)) return a.substring(prefixe.length());
        return defaut;
    }

    static int entier(String[] args, String nom, int defaut) { return Integer.parseInt(texte(args, nom, String.valueOf(defaut))); }
}
