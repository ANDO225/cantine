package cantine;

import java.sql.Date;

public class Paiement {
    private int id;
    private int eleveId;
    private double montant;
    private Date datePaiement;
    private String modePaiement; // ESPECES, MOBILE_MONEY, VIREMENT...
    private String nomEleve;     // pour l'affichage
    private String reference = ""; // numéro de transaction (paiements faits par l'élève)

    public Paiement(int id, int eleveId, double montant, Date datePaiement,
                    String modePaiement, String nomEleve) {
        this.id = id;
        this.eleveId = eleveId;
        this.montant = montant;
        this.datePaiement = datePaiement;
        this.modePaiement = modePaiement;
        this.nomEleve = nomEleve;
    }

    public int getId() { return id; }
    public int getEleveId() { return eleveId; }
    public double getMontant() { return montant; }
    public Date getDatePaiement() { return datePaiement; }
    public String getModePaiement() { return modePaiement; }
    public String getNomEleve() { return nomEleve; }
    public String getReference() { return reference; }
    void setReference(String r) { this.reference = r == null ? "" : r; }

    @Override
    public String toString() {
        return String.format("#%-4d %s | %-25s | %10.2f Ar | %s",
                id, datePaiement, nomEleve, montant, modePaiement);
    }
}
