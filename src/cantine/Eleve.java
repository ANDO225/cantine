package cantine;

public class Eleve {
    private int id;
    private String nom;
    private String prenom;
    private String classe;
    private String contactParent;
    private String username;     // identifiant de connexion ("" = pas de compte)
    private String motDePasse;   // haché (SHA-256)

    public Eleve(int id, String nom, String prenom, String classe, String contactParent) {
        this(id, nom, prenom, classe, contactParent, "", "");
    }

    public Eleve(int id, String nom, String prenom, String classe, String contactParent,
                 String username, String motDePasse) {
        this.id = id;
        this.nom = nom;
        this.prenom = prenom;
        this.classe = classe;
        this.contactParent = contactParent;
        this.username = username == null ? "" : username;
        this.motDePasse = motDePasse == null ? "" : motDePasse;
    }

    public int getId() { return id; }
    public String getNom() { return nom; }
    public String getPrenom() { return prenom; }
    public String getClasse() { return classe; }
    public String getContactParent() { return contactParent; }
    public String getUsername() { return username; }
    public String getMotDePasse() { return motDePasse; }
    public boolean aUnCompte() { return !username.isEmpty(); }

    @Override
    public String toString() {
        return String.format("#%-4d %-15s %-15s Classe: %-8s Parent: %s",
                id, nom, prenom, classe, contactParent);
    }
}
