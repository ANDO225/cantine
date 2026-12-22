package cantine;

import java.awt.BorderLayout;
import java.awt.Component;
import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;

/** Fenêtre principale : un onglet par fonctionnalité. */
public class MainFrame extends JFrame {

    public MainFrame(Admin admin, CantineService service) {
        super("CantineManager - Administration");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1050, 620);
        setLocationRelativeTo(null);

        DashboardPanel dashboard = new DashboardPanel(service);
        ElevesPanel eleves = new ElevesPanel(service);
        MenusPanel menus = new MenusPanel(service);
        RepasPanel repas = new RepasPanel(service);
        PaiementsPanel paiements = new PaiementsPanel(service);

        JTabbedPane onglets = new JTabbedPane();
        onglets.addTab("Tableau de bord", dashboard);
        onglets.addTab("Élèves", eleves);
        onglets.addTab("Menus", menus);
        onglets.addTab("Repas", repas);
        onglets.addTab("Paiements", paiements);

        // Recharge les données de l'onglet à chaque fois qu'on l'ouvre
        onglets.addChangeListener(e -> {
            Component c = onglets.getSelectedComponent();
            if (c == dashboard) dashboard.rafraichir();
            else if (c == eleves) eleves.rafraichir();
            else if (c == menus) menus.rafraichir();
            else if (c == repas) repas.rafraichir();
            else if (c == paiements) paiements.rafraichir();
        });

        JPanel barre = new JPanel(new BorderLayout());
        barre.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
        barre.add(new JLabel("Connecté : " + admin.getUsername()), BorderLayout.WEST);
        barre.add(Ui.bouton("Déconnexion", this, () -> {
            dispose();
            new LoginFrame(service).setVisible(true);
        }), BorderLayout.EAST);

        add(barre, BorderLayout.NORTH);
        add(onglets, BorderLayout.CENTER);
    }
}
