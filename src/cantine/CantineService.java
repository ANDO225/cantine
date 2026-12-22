
package cantine;

import java.sql.Date;
import java.sql.SQLException;
import java.util.*;
import static cantine.Database.*;

public class CantineService {
    public Admin connecter(String username,String motDePasse) throws SQLException {
        String h=Admin.hacher(motDePasse);
        for(Map<String,Object> a:liste("admin"))
            if(chaine(a.get("username")).equals(username)&&chaine(a.get("mot_de_passe")).equals(h))
                return new Admin(entier(a.get("id")),username,h);
        return null;
    }

    public void ajouterEleve(Eleve e)throws SQLException{
        if(e.aUnCompte())verifierIdentifiant(e.getUsername(),-1);
        liste("eleves").add(objet("id",nouvelId(),"nom",e.getNom(),"prenom",e.getPrenom(),
                "classe",e.getClasse(),"contact_parent",e.getContactParent(),
                "username",e.getUsername(),"mot_de_passe",e.getMotDePasse(),"cree_le",System.currentTimeMillis()));sauvegarder();
    }
    public List<Eleve> listerEleves() throws SQLException {List<Eleve> r=new ArrayList<>();
        for(Map<String,Object> m:liste("eleves"))r.add(eleve(m));
        r.sort(Comparator.comparing(Eleve::getNom,String.CASE_INSENSITIVE_ORDER).thenComparing(Eleve::getPrenom,String.CASE_INSENSITIVE_ORDER));return r;}
    public List<Eleve> rechercherEleves(String q) throws SQLException {String x=q==null?"":q.toLowerCase();List<Eleve> r=new ArrayList<>();
        for(Eleve e:listerEleves())if(e.getNom().toLowerCase().contains(x)||e.getPrenom().toLowerCase().contains(x)||e.getClasse().toLowerCase().contains(x))r.add(e);return r;}
    private Eleve eleve(Map<String,Object>m){return new Eleve(entier(m.get("id")),chaine(m.get("nom")),chaine(m.get("prenom")),chaine(m.get("classe")),chaine(m.get("contact_parent")),chaine(m.get("username")),chaine(m.get("mot_de_passe")));}
    public boolean modifierEleve(Eleve e)throws SQLException{for(Map<String,Object>m:liste("eleves"))if(entier(m.get("id"))==e.getId()){
        m.put("nom",e.getNom());m.put("prenom",e.getPrenom());m.put("classe",e.getClasse());m.put("contact_parent",e.getContactParent());sauvegarder();return true;}return false;}
    public Eleve trouverEleve(int id) throws SQLException {for(Eleve e:listerEleves())if(e.getId()==id)return e;return null;}
    public boolean supprimerEleve(int id)throws SQLException{boolean ok=liste("eleves").removeIf(m->entier(m.get("id"))==id);
        if(ok){liste("repas").removeIf(m->entier(m.get("eleve_id"))==id);liste("paiements").removeIf(m->entier(m.get("eleve_id"))==id);sauvegarder();}return ok;}

    private void verifierMenuDuJour(Menu m,int exclu) throws SQLException {if(!Arrays.asList(Menu.TYPES).contains(m.getTypeRepas()))throw new IllegalArgumentException("Numéro de menu invalide (Menu 1, 2 ou 3).");
        int n=0;for(Menu x:rechercherMenuParDate(m.getDate()))if(x.getId()!=exclu){n++;if(x.getTypeRepas().equals(m.getTypeRepas()))throw new IllegalArgumentException(Menu.nomType(m.getTypeRepas())+" existe déjà pour cette date.");}
        if(n>=Menu.TYPES.length)throw new IllegalArgumentException("Trois menus maximum par jour.");}
    /** Crée le menu et retourne son identifiant. */
    public int ajouterMenu(Menu m)throws SQLException{verifierMenuDuJour(m,-1);int id=nouvelId();liste("menus").add(objet("id",id,"date_menu",m.getDate().toString(),"type_repas",m.getTypeRepas(),"description",m.getDescription(),"prix",m.getPrix(),"ingredients",m.getIngredients(),"image","","cree_le",System.currentTimeMillis()));sauvegarder();return id;}
    public List<Menu> listerMenus() throws SQLException {List<Menu>r=new ArrayList<>();for(Map<String,Object>m:liste("menus"))r.add(menu(m));
        r.sort(Comparator.comparing(Menu::getDate).reversed().thenComparing(Menu::getTypeRepas));return r;}
    public List<Menu> rechercherMenuParDate(Date d) throws SQLException {List<Menu>r=new ArrayList<>();for(Menu m:listerMenus())if(m.getDate().equals(d))r.add(m);return r;}
    public Menu trouverMenu(int id) throws SQLException {for(Menu m:listerMenus())if(m.getId()==id)return m;return null;}
    private Menu menu(Map<String,Object>m){return new Menu(entier(m.get("id")),Date.valueOf(chaine(m.get("date_menu"))),chaine(m.get("type_repas")),chaine(m.get("description")),decimal(m.get("prix")),chaine(m.get("ingredients")),chaine(m.get("image")));}
    public boolean modifierMenu(Menu m)throws SQLException{verifierMenuDuJour(m,m.getId());for(Map<String,Object>x:liste("menus"))if(entier(x.get("id"))==m.getId()){
        x.put("date_menu",m.getDate().toString());x.put("type_repas",m.getTypeRepas());x.put("description",m.getDescription());x.put("prix",m.getPrix());if(m.ingredientsOuNull()!=null)x.put("ingredients",m.ingredientsOuNull());sauvegarder();return true;}return false;}
    public boolean supprimerMenu(int id)throws SQLException{Menu menu=trouverMenu(id);boolean ok=liste("menus").removeIf(m->entier(m.get("id"))==id);
        if(ok){liste("repas").removeIf(m->entier(m.get("menu_id"))==id);sauvegarder();if(menu!=null)supprimerFichierImage(menu.getImage());}return ok;}

    public void ajouterRepas(int eleveId,int menuId,Date date,String statut)throws SQLException{
        if(trouverEleve(eleveId)==null||trouverMenu(menuId)==null)throw new IllegalArgumentException("Élève ou menu introuvable.");
        if(!"ANNULE".equals(statut))for(Map<String,Object>m:liste("repas")){if(entier(m.get("eleve_id"))!=eleveId||"ANNULE".equals(m.get("statut")))continue;
            if(entier(m.get("menu_id"))==menuId)throw new IllegalArgumentException("Repas déjà enregistré.");
            if(chaine(m.get("date_repas")).equals(date.toString()))throw new IllegalArgumentException("Cet élève a déjà un déjeuner pour cette date (un seul repas par jour).");}
        liste("repas").add(objet("id",nouvelId(),"eleve_id",eleveId,"menu_id",menuId,"date_repas",date.toString(),"statut",statut));sauvegarder();}
    public List<Repas> listerRepas(Integer eleveId) throws SQLException {List<Repas>r=new ArrayList<>();for(Map<String,Object>m:liste("repas")){
        int eid=entier(m.get("eleve_id"));if(eleveId!=null&&eid!=eleveId)continue;Eleve e=trouverEleve(eid);Menu menu=trouverMenu(entier(m.get("menu_id")));if(e==null||menu==null)continue;
        r.add(new Repas(entier(m.get("id")),eid,entier(m.get("menu_id")),Date.valueOf(chaine(m.get("date_repas"))),chaine(m.get("statut")),e.getNom()+" "+e.getPrenom(),Menu.nomType(menu.getTypeRepas())+" - "+menu.getDescription()));}
        r.sort(Comparator.comparing(Repas::getDateRepas).reversed());return r;}
    public boolean modifierStatutRepas(int id,String statut)throws SQLException{for(Map<String,Object>m:liste("repas"))if(entier(m.get("id"))==id){m.put("statut",statut);sauvegarder();return true;}return false;}
    public boolean supprimerRepas(int id)throws SQLException{return supprimer("repas",id);}
    public void ajouterPaiement(int eid,double montant,Date date,String mode)throws SQLException{if(trouverEleve(eid)==null)throw new IllegalArgumentException("Élève introuvable.");
        liste("paiements").add(objet("id",nouvelId(),"eleve_id",eid,"montant",montant,"date_paiement",date.toString(),"mode_paiement",mode,"cree_le",System.currentTimeMillis()));sauvegarder();}
    public List<Paiement> listerPaiements(Integer eid) throws SQLException {List<Paiement>r=new ArrayList<>();for(Map<String,Object>m:liste("paiements")){
        int id=entier(m.get("eleve_id"));if(eid!=null&&id!=eid)continue;Eleve e=trouverEleve(id);if(e!=null){Paiement p=new Paiement(entier(m.get("id")),id,decimal(m.get("montant")),Date.valueOf(chaine(m.get("date_paiement"))),chaine(m.get("mode_paiement")),e.getNom()+" "+e.getPrenom());p.setReference(chaine(m.get("reference")));r.add(p);}}
        r.sort(Comparator.comparing(Paiement::getDatePaiement).reversed());return r;}
    public boolean supprimerPaiement(int id)throws SQLException{return supprimer("paiements",id);}
    public double calculerSolde(int eid) throws SQLException {double paye=0,du=0;for(Map<String,Object>m:liste("paiements"))if(entier(m.get("eleve_id"))==eid)paye+=decimal(m.get("montant"));
        for(Map<String,Object>m:liste("repas"))if(entier(m.get("eleve_id"))==eid&&("SERVI".equals(m.get("statut"))||"RESERVE".equals(m.get("statut")))){Menu x=trouverMenu(entier(m.get("menu_id")));if(x!=null)du+=x.getPrix();}return paye-du;}
    public void afficherTableauDeBord() throws SQLException {System.out.println("\n===== TABLEAU DE BORD =====");System.out.println("Élèves inscrits      : "+nombreEleves());System.out.println("Menus disponibles    : "+nombreMenus());System.out.println("Repas servis         : "+nombreRepasServis());System.out.printf("Total des paiements  : %.2f Ar%n",totalPaiements());}
    public int nombreEleves() throws SQLException {return liste("eleves").size();}
    public int nombreMenus() throws SQLException {return liste("menus").size();}
    public int nombreRepasServis() throws SQLException {int n=0;for(Map<String,Object>m:liste("repas"))if("SERVI".equals(m.get("statut")))n++;return n;}
    public double totalPaiements() throws SQLException {double n=0;for(Map<String,Object>m:liste("paiements"))n+=decimal(m.get("montant"));return n;}
    private boolean supprimer(String table,int id)throws SQLException{boolean ok=liste(table).removeIf(m->entier(m.get("id"))==id);if(ok)sauvegarder();return ok;}

    // ------------------------------------------------------------------
    // Tableau de bord, rapports, paramètres
    // ------------------------------------------------------------------

    /** Une ligne de la liste « Activité récente ». type : paiement, eleve ou menu. */
    public static class Activite {
        public final String type, titre, detail;
        public final long quand;
        Activite(String type, String titre, String detail, long quand) {
            this.type = type; this.titre = titre; this.detail = detail; this.quand = quand;
        }
    }

    /** Les dernières créations (paiements, élèves, menus), de la plus récente à la plus ancienne. */
    public List<Activite> activiteRecente(int max) throws SQLException {
        List<Activite> r = new ArrayList<>();
        for (Map<String,Object> m : liste("paiements")) {
            if (m.get("cree_le") == null) continue;
            Eleve e = trouverEleve(entier(m.get("eleve_id")));
            r.add(new Activite("paiement", "Nouveau paiement", (e == null ? "" : e.getNom() + " " + e.getPrenom() + " • ")
                    + Web.ar(decimal(m.get("montant"))),
                    (long) decimal(m.get("cree_le"))));
        }
        for (Map<String,Object> m : liste("eleves"))
            if (m.get("cree_le") != null)
                r.add(new Activite("eleve", "Ajout d'élève", chaine(m.get("nom")) + " " + chaine(m.get("prenom")), (long) decimal(m.get("cree_le"))));
        for (Map<String,Object> m : liste("menus"))
            if (m.get("cree_le") != null)
                r.add(new Activite("menu", "Nouveau menu", chaine(m.get("description")), (long) decimal(m.get("cree_le"))));
        r.sort((a, b) -> Long.compare(b.quand, a.quand));
        return r.size() > max ? new ArrayList<>(r.subList(0, max)) : r;
    }

    /** Total des paiements d'un mois (format "aaaa-mm"). */
    public double recettesDuMois(String aaaaMm) throws SQLException {
        double n = 0;
        for (Map<String,Object> m : liste("paiements")) if (chaine(m.get("date_paiement")).startsWith(aaaaMm)) n += decimal(m.get("montant"));
        return n;
    }

    /** Nombre de repas servis dont la date commence par "aaaa-mm". */
    public int repasServisDuMois(String aaaaMm) throws SQLException {
        int n = 0;
        for (Map<String,Object> m : liste("repas")) if ("SERVI".equals(m.get("statut")) && chaine(m.get("date_repas")).startsWith(aaaaMm)) n++;
        return n;
    }

    /** Nombre d'éléments d'une table créés depuis moins de 30 jours (seuls les éléments datés comptent). */
    public int nouveaux30Jours(String table) throws SQLException {
        long limite = System.currentTimeMillis() - 30L * 24 * 3600 * 1000;
        int n = 0;
        for (Map<String,Object> m : liste(table)) if (m.get("cree_le") != null && (long) decimal(m.get("cree_le")) >= limite) n++;
        return n;
    }

    /** Évolution en pourcentage entre deux valeurs. */
    public static int evolution(double maintenant, double avant) {
        if (avant <= 0) return maintenant <= 0 ? 0 : 100;
        return (int) Math.round((maintenant - avant) / avant * 100);
    }

    /** Nombre d'élèves dont le solde est négatif. */
    public int nombreDettes() throws SQLException {
        int n = 0;
        for (Eleve e : listerEleves()) if (calculerSolde(e.getId()) < 0) n++;
        return n;
    }

    public List<Menu> rechercherMenus(String q) throws SQLException {
        String x = q == null ? "" : q.toLowerCase();
        List<Menu> r = new ArrayList<>();
        for (Menu m : listerMenus())
            if (m.getDescription().toLowerCase().contains(x) || m.getDate().toString().contains(x) || m.getTypeRepas().toLowerCase().contains(x.replace(' ', '_').replace('é', 'e').replace('î', 'i'))) r.add(m);
        return r;
    }

    public void changerMotDePasse(int adminId, String ancien, String nouveau) throws SQLException {
        if (nouveau == null || nouveau.length() < 6) throw new IllegalArgumentException("Le nouveau mot de passe doit contenir au moins 6 caractères.");
        for (Map<String,Object> a : liste("admin"))
            if (entier(a.get("id")) == adminId) {
                if (!chaine(a.get("mot_de_passe")).equals(Admin.hacher(ancien))) throw new IllegalArgumentException("Mot de passe actuel incorrect.");
                a.put("mot_de_passe", Admin.hacher(nouveau));
                sauvegarder();
                return;
            }
        throw new IllegalArgumentException("Administrateur introuvable.");
    }

    // ------------------------------------------------------------------
    // Comptes des élèves (connexion, inscription)
    // ------------------------------------------------------------------

    /** Identifiant : 3 à 30 caractères (lettres, chiffres, point, tiret, souligné), unique (admin compris). */
    public void verifierIdentifiant(String username, int exclu) {
        if (username == null || !username.matches("[A-Za-z0-9._-]{3,30}"))
            throw new IllegalArgumentException("Identifiant invalide : 3 à 30 caractères (lettres, chiffres, . - _).");
        if (username.equalsIgnoreCase("admin")) throw new IllegalArgumentException("Cet identifiant est déjà utilisé.");
        for (Map<String,Object> a : liste("admin"))
            if (chaine(a.get("username")).equalsIgnoreCase(username)) throw new IllegalArgumentException("Cet identifiant est déjà utilisé.");
        for (Map<String,Object> m : liste("eleves"))
            if (entier(m.get("id")) != exclu && chaine(m.get("username")).equalsIgnoreCase(username))
                throw new IllegalArgumentException("Cet identifiant est déjà utilisé.");
    }

    public static void verifierMotDePasse(String mdp) {
        if (mdp == null || mdp.length() < 6) throw new IllegalArgumentException("Le mot de passe doit contenir au moins 6 caractères.");
    }

    /** Retourne l'élève correspondant au compte, ou null si l'identifiant ou le mot de passe est faux. */
    public Eleve connecterEleve(String username, String motDePasse) throws SQLException {
        if (username == null || username.isEmpty()) return null;
        String h = Admin.hacher(motDePasse == null ? "" : motDePasse);
        for (Eleve e : listerEleves())
            if (e.aUnCompte() && e.getUsername().equalsIgnoreCase(username) && e.getMotDePasse().equals(h)) return e;
        return null;
    }

    /** Crée ou modifie le compte d'un élève. Mot de passe vide = inchangé. */
    public synchronized void definirCompteEleve(int id, String username, String nouveauMotDePasse) throws SQLException {
        verifierIdentifiant(username, id);
        boolean mdp = nouveauMotDePasse != null && !nouveauMotDePasse.isEmpty();
        if (mdp) verifierMotDePasse(nouveauMotDePasse);
        for (Map<String,Object> m : liste("eleves"))
            if (entier(m.get("id")) == id) {
                if (!mdp && chaine(m.get("mot_de_passe")).isEmpty()) throw new IllegalArgumentException("Choisissez un mot de passe pour ce compte.");
                m.put("username", username);
                if (mdp) m.put("mot_de_passe", Admin.hacher(nouveauMotDePasse));
                sauvegarder();
                return;
            }
        throw new IllegalArgumentException("Élève introuvable.");
    }

    public synchronized void changerMotDePasseEleve(int id, String ancien, String nouveau) throws SQLException {
        verifierMotDePasse(nouveau);
        for (Map<String,Object> m : liste("eleves"))
            if (entier(m.get("id")) == id) {
                if (!chaine(m.get("mot_de_passe")).equals(Admin.hacher(ancien))) throw new IllegalArgumentException("Mot de passe actuel incorrect.");
                m.put("mot_de_passe", Admin.hacher(nouveau));
                sauvegarder();
                return;
            }
        throw new IllegalArgumentException("Compte introuvable.");
    }

    // ------------------------------------------------------------------
    // Photos des menus (fichiers dans data/images)
    // ------------------------------------------------------------------
    private static final java.nio.file.Path DOSSIER_IMAGES = java.nio.file.Paths.get(System.getenv().getOrDefault("DATA_DIR", "data"), "images");
    private static final int IMAGE_MAX = 3 * 1024 * 1024;

    /** Décode une image envoyée par le navigateur ("data:image/jpeg;base64,..."). */
    public static byte[] decoderImage(String donnees) {
        if (donnees == null || !donnees.startsWith("data:image/jpeg;base64,")) throw new IllegalArgumentException("Image invalide (JPEG attendu).");
        byte[] b;
        try { b = Base64.getDecoder().decode(donnees.substring("data:image/jpeg;base64,".length()).trim()); }
        catch (IllegalArgumentException e) { throw new IllegalArgumentException("Image invalide."); }
        if (b.length < 4 || (b[0] & 0xFF) != 0xFF || (b[1] & 0xFF) != 0xD8) throw new IllegalArgumentException("Le fichier n'est pas une image JPEG.");
        if (b.length > IMAGE_MAX) throw new IllegalArgumentException("Image trop lourde (3 Mo maximum).");
        return b;
    }

    /** Enregistre (ou remplace) la photo d'un menu. */
    public synchronized void definirImageMenu(int menuId, byte[] jpeg) throws SQLException {
        for (Map<String,Object> m : liste("menus"))
            if (entier(m.get("id")) == menuId) {
                try {
                    java.nio.file.Files.createDirectories(DOSSIER_IMAGES);
                    String nom = "menu_" + menuId + "_" + System.currentTimeMillis() + ".jpg";
                    java.nio.file.Files.write(DOSSIER_IMAGES.resolve(nom), jpeg);
                    String ancien = chaine(m.get("image"));
                    m.put("image", nom);
                    sauvegarder();
                    supprimerFichierImage(ancien);
                } catch (java.io.IOException e) { throw new SQLException("Impossible d'enregistrer l'image : " + e.getMessage(), e); }
                return;
            }
        throw new IllegalArgumentException("Menu introuvable.");
    }

    public synchronized void retirerImageMenu(int menuId) throws SQLException {
        for (Map<String,Object> m : liste("menus"))
            if (entier(m.get("id")) == menuId) {
                String ancien = chaine(m.get("image"));
                m.put("image", "");
                sauvegarder();
                supprimerFichierImage(ancien);
                return;
            }
    }

    private void supprimerFichierImage(String nom) {
        if (nom == null || !nom.matches("[A-Za-z0-9_.-]+\\.jpg")) return;
        try { java.nio.file.Files.deleteIfExists(DOSSIER_IMAGES.resolve(nom)); } catch (java.io.IOException ignore) { }
    }

    /** Contenu d'une photo, ou null si elle n'existe pas (le nom est vérifié : pas de chemin). */
    public byte[] lireImage(String nom) {
        if (nom == null || !nom.matches("[A-Za-z0-9_.-]+\\.jpg")) return null;
        try { return java.nio.file.Files.readAllBytes(DOSSIER_IMAGES.resolve(nom)); } catch (java.io.IOException e) { return null; }
    }

    // ------------------------------------------------------------------
    // Commandes et paiements faits par l'élève
    // ------------------------------------------------------------------

    /** Repas non annulé de l'élève à une date, ou null. */
    public Repas repasActifLe(int eleveId, Date date) throws SQLException {
        for (Repas r : listerRepas(eleveId)) if (r.getDateRepas().equals(date) && !"ANNULE".equals(r.getStatut())) return r;
        return null;
    }

    /** L'élève commande un menu (payé avec son solde). Un seul déjeuner par jour. */
    public synchronized void commander(int eleveId, int menuId) throws SQLException {
        Menu menu = trouverMenu(menuId);
        if (trouverEleve(eleveId) == null) throw new IllegalArgumentException("Compte introuvable.");
        if (menu == null) throw new IllegalArgumentException("Ce menu n'existe plus.");
        if (menu.getDate().toLocalDate().isBefore(java.time.LocalDate.now())) throw new IllegalArgumentException("Ce menu est déjà passé.");
        if (repasActifLe(eleveId, menu.getDate()) != null) throw new IllegalArgumentException("Vous avez déjà commandé un déjeuner pour cette date.");
        double solde = calculerSolde(eleveId);
        if (solde < menu.getPrix()) throw new IllegalArgumentException("Solde insuffisant : il vous manque " + Web.ar(menu.getPrix() - solde) + ". Rechargez votre compte.");
        ajouterRepas(eleveId, menuId, menu.getDate(), "RESERVE");
    }

    /** L'élève annule une de ses commandes non encore servies ; le montant revient sur son solde. */
    public synchronized void annulerCommande(int eleveId, int repasId) throws SQLException {
        for (Map<String,Object> m : liste("repas"))
            if (entier(m.get("id")) == repasId && entier(m.get("eleve_id")) == eleveId) {
                if (!"RESERVE".equals(m.get("statut"))) throw new IllegalArgumentException("Seule une commande réservée peut être annulée.");
                if (Date.valueOf(chaine(m.get("date_repas"))).toLocalDate().isBefore(java.time.LocalDate.now()))
                    throw new IllegalArgumentException("Cette commande est passée, elle ne peut plus être annulée.");
                m.put("statut", "ANNULE");
                sauvegarder();
                return;
            }
        throw new IllegalArgumentException("Commande introuvable.");
    }

    public static final String[] MODES_MOBILE = { "MVOLA", "ORANGE_MONEY", "AIRTEL_MONEY" };

    /**
     * Recharge du compte par mobile money. SIMULATION : aucune vraie transaction, le paiement
     * est enregistré tout de suite. Retourne la référence de la transaction.
     */
    public synchronized String recharger(int eleveId, double montant, String mode, String telephone) throws SQLException {
        if (trouverEleve(eleveId) == null) throw new IllegalArgumentException("Compte introuvable.");
        if (!Arrays.asList(MODES_MOBILE).contains(mode)) throw new IllegalArgumentException("Mode de paiement invalide.");
        if (montant < 500 || montant > 1000000) throw new IllegalArgumentException("Le montant doit être compris entre 500 et 1 000 000 Ar.");
        String tel = telephone == null ? "" : telephone.replaceAll("[\\s.-]", "");
        if (!tel.matches("03\\d{8}")) throw new IllegalArgumentException("Numéro de téléphone invalide (10 chiffres, ex : 034 12 345 67).");
        String ref = "CM-" + java.time.LocalDate.now().toString().replace("-", "") + "-" + String.format("%06d", new java.util.Random().nextInt(1000000));
        liste("paiements").add(objet("id", nouvelId(), "eleve_id", eleveId, "montant", montant, "date_paiement", java.time.LocalDate.now().toString(),
                "mode_paiement", mode, "telephone", tel, "reference", ref, "cree_le", System.currentTimeMillis()));
        sauvegarder();
        return ref;
    }
}
