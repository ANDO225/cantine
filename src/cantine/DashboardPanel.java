package cantine;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.sql.SQLException;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

/** Tableau de bord : les quatre chiffres clés de la cantine. */
public class DashboardPanel extends JPanel {
    private final CantineService service;
    private final JLabel lblEleves = valeur();
    private final JLabel lblMenus = valeur();
    private final JLabel lblRepas = valeur();
    private final JLabel lblPaiements = valeur();

    public DashboardPanel(CantineService service) {
        this.service = service;
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));

        JPanel grille = new JPanel(new GridLayout(2, 2, 15, 15));
        grille.add(carte("Élèves inscrits", lblEleves));
        grille.add(carte("Menus disponibles", lblMenus));
        grille.add(carte("Repas servis", lblRepas));
        grille.add(carte("Total des paiements", lblPaiements));
        add(grille, BorderLayout.CENTER);

        JPanel bas = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        bas.add(Ui.bouton("Actualiser", this, this::rafraichir));
        add(bas, BorderLayout.SOUTH);

        rafraichir();
    }

    private static JLabel valeur() {
        JLabel l = new JLabel("-", SwingConstants.CENTER);
        l.setFont(l.getFont().deriveFont(Font.BOLD, 30f));
        return l;
    }

    private static JPanel carte(String titre, JLabel valeur) {
        JPanel p = new JPanel(new BorderLayout());
        p.setBorder(BorderFactory.createTitledBorder(titre));
        p.add(valeur, BorderLayout.CENTER);
        return p;
    }

    public void rafraichir() {
        try {
            lblEleves.setText(String.valueOf(service.nombreEleves()));
            lblMenus.setText(String.valueOf(service.nombreMenus()));
            lblRepas.setText(String.valueOf(service.nombreRepasServis()));
            lblPaiements.setText(String.format("%.2f Ar", service.totalPaiements()));
        } catch (SQLException ex) {
            Ui.erreur(this, ex);
        }
    }
}
