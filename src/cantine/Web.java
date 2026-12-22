package cantine;

import com.sun.net.httpserver.HttpExchange;
import java.io.IOException;
import java.io.OutputStream;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.sql.Date;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import java.util.function.Supplier;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Outils communs aux pages web : lecture des requêtes, réponses, session de l'admin, gabarit HTML. */
public class Web {
    private static final Map<String, Admin> SESSIONS = new ConcurrentHashMap<>();
    private static final Map<String, Integer> SESSIONS_ELEVES = new ConcurrentHashMap<>();
    private static final SecureRandom ALEA = new SecureRandom();

    /** { adresse, libellé, icône } */
    private static final String[][] MENU_NAV = {
            { "dashboard", "Accueil", "home" },
            { "eleves", "Gestion des Élèves", "users" },
            { "menus", "Menus", "cloche" },
            { "repas", "Repas", "fourchette" },
            { "paiements", "Paiements", "carte" },
            { "rapports", "Rapports", "graphique" },
            { "parametres", "Paramètres", "reglages" } };

    /** Fournit le nombre d'alertes (élèves en dette) affiché sur la cloche ; branché par Pages. */
    public static Supplier<Integer> alertes = () -> 0;

    // ------------------------------------------------------------------
    // Texte et lecture des données envoyées par le navigateur
    // ------------------------------------------------------------------

    /** Protège le texte avant de l'écrire dans une page HTML. */
    public static String esc(Object o) {
        if (o == null) return "";
        return o.toString().replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }

    public static Map<String, String> parse(String brut) {
        Map<String, String> m = new HashMap<>();
        if (brut == null || brut.isEmpty()) return m;
        for (String paire : brut.split("&")) {
            if (paire.isEmpty()) continue;
            int i = paire.indexOf('=');
            String cle = i < 0 ? paire : paire.substring(0, i);
            String valeur = i < 0 ? "" : paire.substring(i + 1);
            m.put(URLDecoder.decode(cle, StandardCharsets.UTF_8), URLDecoder.decode(valeur, StandardCharsets.UTF_8));
        }
        return m;
    }

    /** Paramètres de l'adresse (?q=...). */
    public static Map<String, String> query(HttpExchange ex) {
        return parse(ex.getRequestURI().getRawQuery());
    }

    /** Champs d'un formulaire envoyé en POST. */
    public static Map<String, String> form(HttpExchange ex) throws IOException {
        return parse(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
    }

    /** Valeur d'un champ, sans espaces autour ("" s'il est absent). */
    public static String v(Map<String, String> m, String cle) {
        String s = m.get(cle);
        return s == null ? "" : s.trim();
    }

    public static int entier(String s, String champ) {
        try {
            return Integer.parseInt(s.trim());
        } catch (Exception e) {
            throw new IllegalArgumentException(champ + " invalide.");
        }
    }

    public static double nombre(String s, String champ) {
        try {
            return Double.parseDouble(s.trim().replace(',', '.'));
        } catch (Exception e) {
            throw new IllegalArgumentException(champ + " invalide (nombre attendu).");
        }
    }

    public static Date date(String s, String champ) {
        try {
            return Date.valueOf(s.trim());
        } catch (Exception e) {
            throw new IllegalArgumentException(champ + " invalide (format aaaa-mm-jj).");
        }
    }

    // ------------------------------------------------------------------
    // Réponses
    // ------------------------------------------------------------------

    public static void envoyer(HttpExchange ex, int code, String type, byte[] corps) throws IOException {
        ex.getResponseHeaders().set("Content-Type", type);
        if (corps.length == 0) {
            ex.sendResponseHeaders(code, -1);
        } else {
            ex.sendResponseHeaders(code, corps.length);
            try (OutputStream os = ex.getResponseBody()) {
                os.write(corps);
            }
        }
    }

    public static void html(HttpExchange ex, String page) throws IOException {
        envoyer(ex, 200, "text/html; charset=UTF-8", page.getBytes(StandardCharsets.UTF_8));
    }

    public static void redirect(HttpExchange ex, String adresse) throws IOException {
        ex.getResponseHeaders().set("Location", adresse);
        ex.sendResponseHeaders(303, -1);
    }

    /** Redirige vers une page en y joignant un message vert (ok) ou rouge (erreur). */
    public static void retour(HttpExchange ex, String chemin, boolean ok, String message) throws IOException {
        String sep = chemin.contains("?") ? "&" : "?";
        redirect(ex, chemin + sep + (ok ? "ok=" : "err=") + URLEncoder.encode(message, StandardCharsets.UTF_8));
    }

    // ------------------------------------------------------------------
    // Session de l'administrateur (cookie)
    // ------------------------------------------------------------------

    private static String tokenSession(HttpExchange ex) {
        String cookie = ex.getRequestHeaders().getFirst("Cookie");
        if (cookie == null) return null;
        for (String c : cookie.split(";")) {
            String[] kv = c.trim().split("=", 2);
            if (kv.length == 2 && kv[0].equals("SID")) return kv[1];
        }
        return null;
    }

    /** Retourne l'admin connecté, ou null si personne n'est connecté. */
    public static Admin admin(HttpExchange ex) {
        String token = tokenSession(ex);
        return token == null ? null : SESSIONS.get(token);
    }

    public static void ouvrirSession(HttpExchange ex, Admin a) {
        byte[] b = new byte[24];
        ALEA.nextBytes(b);
        String token = HexFormat.of().formatHex(b);
        SESSIONS.put(token, a);
        ex.getResponseHeaders().add("Set-Cookie", "SID=" + token + "; Path=/; HttpOnly; SameSite=Lax");
    }

    /** Identifiant de l'élève connecté, ou null. */
    public static Integer eleveId(HttpExchange ex) {
        String token = tokenSession(ex);
        return token == null ? null : SESSIONS_ELEVES.get(token);
    }

    public static void ouvrirSessionEleve(HttpExchange ex, int eleveId) {
        byte[] b = new byte[24];
        ALEA.nextBytes(b);
        String token = HexFormat.of().formatHex(b);
        SESSIONS_ELEVES.put(token, eleveId);
        ex.getResponseHeaders().add("Set-Cookie", "SID=" + token + "; Path=/; HttpOnly; SameSite=Lax");
    }

    public static void fermerSession(HttpExchange ex) {
        String token = tokenSession(ex);
        if (token != null) { SESSIONS.remove(token); SESSIONS_ELEVES.remove(token); }
        ex.getResponseHeaders().add("Set-Cookie", "SID=; Path=/; Max-Age=0");
    }

    // ------------------------------------------------------------------
    // Gabarit HTML commun
    // ------------------------------------------------------------------

    private static String debut(String titre, String classeBody) {
        return "<!DOCTYPE html>\n<html lang=\"fr\">\n<head>\n"
                + "<meta charset=\"UTF-8\">\n"
                + "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">\n"
                + "<title>" + esc(titre) + " - Cantine Scolaire</title>\n"
                + "<link rel=\"stylesheet\" href=\"/style.css\">\n"
                + "</head>\n<body" + (classeBody == null ? "" : " class=\"" + classeBody + "\"") + ">\n"
                + "<div class=\"fond\" aria-hidden=\"true\"></div>\n";
    }

    /** Icône SVG (contour) à partir de son nom. */
    public static String icone(String nom) {
        String d;
        switch (nom) {
            case "home": d = "<path d=\"M3 10.5 12 3l9 7.5V20a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1z\"/>"; break;
            case "users": d = "<circle cx=\"9\" cy=\"8\" r=\"3.5\"/><path d=\"M2.5 20c0-3.6 2.9-6 6.5-6s6.5 2.4 6.5 6\"/>"
                    + "<circle cx=\"17.5\" cy=\"9\" r=\"2.8\"/><path d=\"M17 14.2c2.8.2 4.5 2 4.5 5.3\"/>"; break;
            case "cloche": d = "<path d=\"M3 18h18\"/><path d=\"M5 18a7 7 0 0 1 14 0\"/><path d=\"M12 11V9\"/><path d=\"M10.3 8h3.4\"/>"; break;
            case "fourchette": d = "<path d=\"M7 3v8\"/><path d=\"M4 3v5a3 3 0 0 0 6 0V3\"/><path d=\"M7 11v10\"/>"
                    + "<path d=\"M17 21V3c-2.2 1.4-3.5 4-3.5 7.5V13H17\"/>"; break;
            case "carte": d = "<rect x=\"2.5\" y=\"5\" width=\"19\" height=\"14\" rx=\"2.5\"/><path d=\"M2.5 10h19\"/><path d=\"M6 15h4\"/>"; break;
            case "graphique": d = "<path d=\"M5 20v-9\"/><path d=\"M12 20V4\"/><path d=\"M19 20v-6\"/>"; break;
            case "reglages": d = "<circle cx=\"12\" cy=\"12\" r=\"3\"/><path d=\"M12 2.5v3M12 18.5v3M2.5 12h3M18.5 12h3M5.3 5.3l2.1 2.1M16.6 16.6l2.1 2.1M18.7 5.3l-2.1 2.1M7.4 16.6l-2.1 2.1\"/>"; break;
            case "sortie": d = "<path d=\"M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4\"/><path d=\"m16 17 5-5-5-5\"/><path d=\"M21 12H9\"/>"; break;
            case "cloche-alerte": d = "<path d=\"M6 8a6 6 0 0 1 12 0c0 7 3 9 3 9H3s3-2 3-9\"/><path d=\"M10.3 21a1.94 1.94 0 0 0 3.4 0\"/>"; break;
            case "recherche": d = "<circle cx=\"11\" cy=\"11\" r=\"7\"/><path d=\"m21 21-4.3-4.3\"/>"; break;
            case "calendrier": d = "<rect x=\"3\" y=\"4\" width=\"18\" height=\"18\" rx=\"2.5\"/><path d=\"M16 2v4M8 2v4M3 10h18\"/>"; break;
            case "coche": d = "<path d=\"M20 6 9 17l-5-5\"/>"; break;
            case "fleche": d = "<path d=\"M5 12h14\"/><path d=\"m12 5 7 7-7 7\"/>"; break;
            case "chevron": d = "<path d=\"m6 9 6 6 6-6\"/>"; break;
            case "coeur": d = "<path d=\"M12 21s-7.5-4.6-9-9.5A5 5 0 0 1 12 7a5 5 0 0 1 9 4.5C19.5 16.4 12 21 12 21z\"/>"; break;
            default: d = "";
        }
        return "<svg class=\"ico\" viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"1.9\" "
                + "stroke-linecap=\"round\" stroke-linejoin=\"round\" aria-hidden=\"true\">" + d + "</svg>";
    }

    /** Toque de chef avec fourchette et cuillère (logo). */
    private static final String LOGO = "<svg class=\"logo-svg\" viewBox=\"0 0 120 100\" aria-hidden=\"true\">"
            + "<defs><linearGradient id=\"lg\" x1=\"0\" y1=\"0\" x2=\"1\" y2=\"1\"><stop offset=\"0\" stop-color=\"#ffffff\"/>"
            + "<stop offset=\"1\" stop-color=\"#d9ccff\"/></linearGradient></defs>"
            + "<path d=\"M32 52a18 18 0 0 1 4-35 22 22 0 0 1 42-2 19 19 0 0 1 12 34z\" fill=\"url(#lg)\"/>"
            + "<rect x=\"34\" y=\"50\" width=\"54\" height=\"26\" rx=\"7\" fill=\"url(#lg)\"/>"
            + "<circle cx=\"52\" cy=\"62\" r=\"3.2\" fill=\"#4b3fd1\"/><circle cx=\"70\" cy=\"62\" r=\"3.2\" fill=\"#4b3fd1\"/>"
            + "<path d=\"M54 69q7 6 14 0\" stroke=\"#4b3fd1\" stroke-width=\"2.6\" fill=\"none\" stroke-linecap=\"round\"/>"
            + "<g stroke=\"#a78bfa\" stroke-width=\"3\" stroke-linecap=\"round\" fill=\"none\">"
            + "<path d=\"M22 58v34M17 58v10a5 5 0 0 0 10 0V58\"/><path d=\"M100 58c-6 6-7 14-2 20l-1 14\"/></g></svg>";

    private static String entete(Admin a) {
        int n = 0;
        try {
            n = alertes.get();
        } catch (RuntimeException ignore) {
            // la cloche reste vide si les données sont illisibles
        }
        String initiale = a.getUsername().isEmpty() ? "A" : a.getUsername().substring(0, 1).toUpperCase();
        return "<header class=\"top\">\n"
                + "<form class=\"recherche-globale\" method=\"get\" action=\"/recherche\" role=\"search\">"
                + icone("recherche")
                + "<input type=\"search\" name=\"q\" placeholder=\"Rechercher un élève, un menu...\" aria-label=\"Recherche\">"
                + "</form>\n"
                + "<a class=\"cloche\" href=\"/paiements\" title=\"" + n + " élève(s) en dette\" aria-label=\"Alertes\">"
                + icone("cloche-alerte") + (n > 0 ? "<span class=\"pastille\">" + n + "</span>" : "") + "</a>\n"
                + "<details class=\"compte\"><summary><span class=\"avatar\">" + esc(initiale) + "</span>"
                + "<span class=\"nom\">" + esc(a.getUsername()) + "</span>" + icone("chevron") + "</summary>"
                + "<div class=\"menu-compte\"><a href=\"/parametres\">Paramètres</a><a href=\"/logout\">Déconnexion</a></div></details>\n"
                + "</header>\n";
    }

    /** Page d'administration : barre latérale + en-tête + messages + contenu + pied de page. */
    public static String page(String titre, String actif, Admin a, Map<String, String> q, String contenu) {
        return cadre(titre, actif, MENU_NAV, "/dashboard", entete(a), q, contenu);
    }

    /** { adresse, libellé, icône } du côté élève. */
    private static final String[][] MENU_ELEVE = {
            { "e/accueil", "Accueil", "home" },
            { "e/menus", "Commander un repas", "cloche" },
            { "e/commandes", "Mes commandes", "fourchette" },
            { "e/paiements", "Paiements", "carte" },
            { "e/profil", "Mon profil", "users" } };

    /** Page de l'espace élève (même cadre que l'administration, autre menu et autre en-tête). */
    public static String pageEleve(String titre, String actif, Eleve e, double solde, Map<String, String> q, String contenu) {
        String initiale = e.getPrenom().isEmpty() ? "E" : e.getPrenom().substring(0, 1).toUpperCase();
        String entete = "<header class=\"top\">\n"
                + "<a class=\"pilule solde-pilule" + (solde < 0 ? " negatif" : "") + "\" href=\"/e/paiements\" title=\"Recharger mon compte\">"
                + icone("carte") + "Solde : <b>" + ar(solde) + "</b></a>\n"
                + "<details class=\"compte\"><summary><span class=\"avatar\">" + esc(initiale) + "</span>"
                + "<span class=\"nom\">" + esc(e.getPrenom()) + "</span>" + icone("chevron") + "</summary>"
                + "<div class=\"menu-compte\"><a href=\"/e/profil\">Mon profil</a><a href=\"/logout\">Déconnexion</a></div></details>\n"
                + "</header>\n";
        return cadre(titre, actif, MENU_ELEVE, "/e/accueil", entete, q, contenu);
    }

    private static String cadre(String titre, String actif, String[][] navigation, String accueil, String entete,
            Map<String, String> q, String contenu) {
        StringBuilder h = new StringBuilder(debut(titre, null));
        h.append("<div class=\"app\">\n<aside class=\"lateral\">\n");
        h.append("<a class=\"marque\" href=\"").append(accueil).append("\">").append(LOGO)
                .append("<span class=\"marque-nom\">Cantine <b>Scolaire</b></span>")
                .append("<span class=\"marque-slogan\">Bien manger, bien apprendre !</span></a>\n<nav>\n");
        for (String[] item : navigation) {
            h.append("<a href=\"/").append(item[0]).append("\"")
                    .append(item[0].equals(actif) ? " class=\"actif\" aria-current=\"page\"" : "")
                    .append(">").append(icone(item[2])).append("<span>").append(item[1]).append("</span></a>\n");
        }
        h.append("</nav>\n<a class=\"deconnexion\" href=\"/logout\">").append(icone("sortie"))
                .append("<span>Déconnexion</span></a>\n</aside>\n");
        h.append("<div class=\"colonne\">\n").append(entete).append("<main>\n");
        if (q != null && q.get("ok") != null) {
            h.append("<p class=\"flash ok\" role=\"status\">").append(esc(q.get("ok"))).append("</p>\n");
        }
        if (q != null && q.get("err") != null) {
            h.append("<p class=\"flash err\" role=\"alert\">").append(esc(q.get("err"))).append("</p>\n");
        }
        h.append(contenu).append("\n</main>\n");
        h.append("<footer class=\"pied\"><span class=\"coeur\">").append(icone("coeur"))
                .append("</span> Cantine Scolaire © ").append(java.time.Year.now().getValue())
                .append(" &nbsp;|&nbsp; Ensemble pour une meilleure alimentation</footer>\n");
        h.append("</div>\n</div>\n</body>\n</html>\n");
        return h.toString();
    }

    /** Page de connexion (sans barre latérale). */
    public static String pageLogin(String erreur) {
        StringBuilder h = new StringBuilder(debut("Connexion", "login"));
        h.append("<main class=\"login-box\">\n").append(LOGO)
                .append("<h1>Cantine <b>Scolaire</b></h1>\n<p class=\"soustitre\">Bien manger, bien apprendre !</p>\n");
        if (erreur != null) {
            h.append("<p class=\"flash err\" role=\"alert\">").append(esc(erreur)).append("</p>\n");
        }
        h.append("<form method=\"post\" action=\"/login\">\n"
                + "<label>Nom d'utilisateur\n<input type=\"text\" name=\"username\" required autofocus autocomplete=\"username\"></label>\n"
                + "<label>Mot de passe\n<input type=\"password\" name=\"password\" required autocomplete=\"current-password\"></label>\n"
                + "<button type=\"submit\">Se connecter</button>\n"
                + "</form>\n<p class=\"bas-login\">Nouvel élève ? <a class=\"lien\" href=\"/inscription\">Créer mon compte</a></p>\n"
                + "</main>\n</body>\n</html>\n");
        return h.toString();
    }

    /** Page de création de compte élève. */
    public static String pageInscription(String erreur) {
        StringBuilder h = new StringBuilder(debut("Créer un compte", "login"));
        h.append("<main class=\"login-box large\">\n").append(LOGO)
                .append("<h1>Créer mon <b>compte</b></h1>\n<p class=\"soustitre\">Commandez vos repas et payez en ligne.</p>\n");
        if (erreur != null) {
            h.append("<p class=\"flash err\" role=\"alert\">").append(esc(erreur)).append("</p>\n");
        }
        h.append("<form method=\"post\" action=\"/inscription\">\n"
                + "<div class=\"deux\"><label>Nom\n<input type=\"text\" name=\"nom\" maxlength=\"60\" required autofocus></label>\n"
                + "<label>Prénom\n<input type=\"text\" name=\"prenom\" maxlength=\"60\" required></label></div>\n"
                + "<div class=\"deux\"><label>Classe\n<input type=\"text\" name=\"classe\" maxlength=\"30\" required></label>\n"
                + "<label>Contact parent / tuteur\n<input type=\"text\" name=\"contact\" maxlength=\"100\"></label></div>\n"
                + "<label>Identifiant (3 à 30 caractères)\n<input type=\"text\" name=\"username\" pattern=\"[A-Za-z0-9._-]{3,30}\" required autocomplete=\"username\"></label>\n"
                + "<div class=\"deux\"><label>Mot de passe (6 minimum)\n<input type=\"password\" name=\"password\" minlength=\"6\" required autocomplete=\"new-password\"></label>\n"
                + "<label>Confirmation\n<input type=\"password\" name=\"confirmation\" minlength=\"6\" required autocomplete=\"new-password\"></label></div>\n"
                + "<button type=\"submit\">Créer mon compte</button>\n"
                + "</form>\n<p class=\"bas-login\">Déjà un compte ? <a class=\"lien\" href=\"/login\">Se connecter</a></p>\n"
                + "</main>\n</body>\n</html>\n");
        return h.toString();
    }

    /** Bouton "Supprimer" avec confirmation (petit JavaScript). */
    public static String boutonSupprimer(String action, int id, String confirmation) {
        return "<form class=\"inline\" method=\"post\" action=\"" + action + "\" onsubmit=\"return confirm('"
                + esc(confirmation).replace("&#39;", "\\&#39;") + "');\">"
                + "<input type=\"hidden\" name=\"id\" value=\"" + id + "\">"
                + "<button type=\"submit\" class=\"danger small\">Supprimer</button></form>";
    }

    /** Nom lisible d'un type de repas. */
    public static String libelle(String type) {
        if (type == null) return "";
        if (type.startsWith("MENU_")) return Menu.nomType(type);
        switch (type) {
            case "PETIT_DEJEUNER": return "Petit-déjeuner";
            case "DEJEUNER": return "Déjeuner";
            case "DINER": return "Dîner";
            default: return type;
        }
    }

    /** Montant en ariary : "1 250 000 Ar" (décimales seulement s'il y en a). */
    public static String ar(double montant) {
        DecimalFormatSymbols sy = new DecimalFormatSymbols(Locale.FRANCE);
        sy.setGroupingSeparator('\u00A0');
        sy.setDecimalSeparator(',');
        return new DecimalFormat(montant == Math.rint(montant) ? "#,##0" : "#,##0.00", sy).format(montant) + "\u00A0Ar";
    }

    // ------------------------------------------------------------------
    // Éléments d'affichage des menus (photo, ingrédients, dates)
    // ------------------------------------------------------------------

    /** Photo du menu, ou un cadre décoratif s'il n'y en a pas. */
    public static String photo(Menu m, String classe) {
        if (m.getImage().isEmpty()) {
            return "<div class=\"photo sans-photo " + classe + "\" role=\"img\" aria-label=\"Pas de photo\">" + icone("fourchette") + "</div>";
        }
        return "<img class=\"photo " + classe + "\" src=\"/img/" + esc(m.getImage()) + "\" alt=\"" + esc(m.getDescription()) + "\" loading=\"lazy\">";
    }

    /** Ingrédients sous forme de pastilles. */
    public static String ingredients(Menu m) {
        java.util.List<String> l = m.listeIngredients();
        if (l.isEmpty()) return "<p class=\"aide\">Ingrédients non précisés.</p>";
        StringBuilder b = new StringBuilder("<ul class=\"ingredients\">");
        for (String i : l) b.append("<li>").append(esc(i)).append("</li>");
        return b.append("</ul>").toString();
    }

    private static final String[] JOURS = { "Lundi", "Mardi", "Mercredi", "Jeudi", "Vendredi", "Samedi", "Dimanche" };
    private static final String[] MOIS_LONGS = { "janvier", "février", "mars", "avril", "mai", "juin", "juillet", "août",
            "septembre", "octobre", "novembre", "décembre" };

    /** "Aujourd'hui", "Demain" ou "Lundi 7 décembre". */
    public static String jourLisible(java.time.LocalDate d) {
        java.time.LocalDate auj = java.time.LocalDate.now();
        if (d.equals(auj)) return "Aujourd'hui";
        if (d.equals(auj.plusDays(1))) return "Demain";
        return JOURS[d.getDayOfWeek().getValue() - 1] + " " + d.getDayOfMonth() + " " + MOIS_LONGS[d.getMonthValue() - 1];
    }

    /** Nom lisible d'un mode de paiement. */
    public static String modeLisible(String mode) {
        if (mode == null) return "";
        switch (mode) {
            case "MVOLA": return "MVola";
            case "ORANGE_MONEY": return "Orange Money";
            case "AIRTEL_MONEY": return "Airtel Money";
            case "ESPECES": return "Espèces";
            case "MOBILE_MONEY": return "Mobile Money";
            case "VIREMENT": return "Virement";
            default: return mode;
        }
    }
}
