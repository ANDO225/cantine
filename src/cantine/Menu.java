package cantine;

import java.sql.Date;
import java.util.ArrayList;
import java.util.List;

/**
 * Un menu du déjeuner. Il y a un seul repas par jour (le déjeuner) et trois menus au choix :
 * MENU_1, MENU_2 et MENU_3. L'administrateur ajoute pour chacun une photo et la liste des ingrédients.
 */
public class Menu {
    /** Les 3 menus possibles pour le déjeuner d'un jour. */
    public static final String[] TYPES = { "MENU_1", "MENU_2", "MENU_3" };

    private int id;
    private Date date;
    private String typeRepas;     // MENU_1, MENU_2 ou MENU_3
    private String description;   // nom du plat
    private double prix;
    private String ingredients;   // texte libre ; null = "ne pas modifier" lors d'une modification
    private String image;         // nom du fichier dans data/images ("" = pas de photo)

    public Menu(int id, Date date, String typeRepas, String description, double prix) {
        this(id, date, typeRepas, description, prix, null, "");
    }

    public Menu(int id, Date date, String typeRepas, String description, double prix,
                String ingredients, String image) {
        this.id = id;
        this.date = date;
        this.typeRepas = typeRepas;
        this.description = description;
        this.prix = prix;
        this.ingredients = ingredients;
        this.image = image == null ? "" : image;
    }

    public int getId() { return id; }
    public Date getDate() { return date; }
    public String getTypeRepas() { return typeRepas; }
    public String getDescription() { return description; }
    public double getPrix() { return prix; }
    public String getIngredients() { return ingredients == null ? "" : ingredients; }
    /** null si l'appelant n'a rien précisé (ancien code console / Swing). */
    String ingredientsOuNull() { return ingredients; }
    public String getImage() { return image; }

    /** "MENU_2" -> "Menu 2". */
    public static String nomType(String type) {
        if (type != null && type.startsWith("MENU_")) return "Menu " + type.substring(5);
        return type == null ? "" : type;
    }

    /** Ingrédients découpés (séparés par virgule, point-virgule ou retour à la ligne). */
    public List<String> listeIngredients() {
        List<String> r = new ArrayList<>();
        for (String s : getIngredients().split("[,;\\n\\r]+")) {
            s = s.trim();
            if (!s.isEmpty()) r.add(s);
        }
        return r;
    }

    @Override
    public String toString() {
        return String.format("#%-4d %s | %-7s | %-30s | %.2f Ar", id, date, nomType(typeRepas), description, prix);
    }
}
