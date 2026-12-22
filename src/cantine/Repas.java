package cantine;

import java.sql.Date;

public class Repas {
    private int id;
    private int eleveId;
    private int menuId;
    private Date dateRepas;
    private String statut; // RESERVE, SERVI ou ANNULE
    private String nomEleve;       // pour l'affichage
    private String descriptionMenu; // pour l'affichage

    public Repas(int id, int eleveId, int menuId, Date dateRepas, String statut,
                 String nomEleve, String descriptionMenu) {
        this.id = id;
        this.eleveId = eleveId;
        this.menuId = menuId;
        this.dateRepas = dateRepas;
        this.statut = statut;
        this.nomEleve = nomEleve;
        this.descriptionMenu = descriptionMenu;
    }

    public int getId() { return id; }
    public int getEleveId() { return eleveId; }
    public int getMenuId() { return menuId; }
    public Date getDateRepas() { return dateRepas; }
    public String getStatut() { return statut; }
    public String getNomEleve() { return nomEleve; }
    public String getDescriptionMenu() { return descriptionMenu; }

    @Override
    public String toString() {
        return String.format("#%-4d %s | %-25s | %-30s | %s",
                id, dateRepas, nomEleve, descriptionMenu, statut);
    }
}
