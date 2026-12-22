package cantine;

import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingConstants;

/** Fenêtre de connexion de l'administrateur. */
public class LoginFrame extends JFrame {
    private final CantineService service;
    private final JTextField champUser = new JTextField(16);
    private final JPasswordField champMdp = new JPasswordField(16);
    private int essais = 0;

    public LoginFrame(CantineService service) {
        super("CantineManager - Connexion");
        this.service = service;
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        JPanel p = new JPanel(new GridBagLayout());
        p.setBorder(BorderFactory.createEmptyBorder(20, 30, 20, 30));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(6, 6, 6, 6);
        c.fill = GridBagConstraints.HORIZONTAL;

        JLabel titre = new JLabel("CantineManager", SwingConstants.CENTER);
        titre.setFont(titre.getFont().deriveFont(java.awt.Font.BOLD, 22f));
        c.gridx = 0; c.gridy = 0; c.gridwidth = 2;
        p.add(titre, c);

        c.gridwidth = 1;
        c.gridx = 0; c.gridy = 1;
        p.add(new JLabel("Nom d'utilisateur :"), c);
        c.gridx = 1;
        p.add(champUser, c);

        c.gridx = 0; c.gridy = 2;
        p.add(new JLabel("Mot de passe :"), c);
        c.gridx = 1;
        p.add(champMdp, c);

        JButton ok = new JButton("Se connecter");
        ok.addActionListener(e -> connecter());
        champMdp.addActionListener(e -> connecter());
        c.gridx = 0; c.gridy = 3; c.gridwidth = 2;
        p.add(ok, c);

        getRootPane().setDefaultButton(ok);
        setContentPane(p);
        pack();
        setLocationRelativeTo(null);
        setResizable(false);
    }

    private void connecter() {
        String user = champUser.getText().trim();
        String mdp = new String(champMdp.getPassword());
        try {
            Admin a = service.connecter(user, mdp);
            if (a != null) {
                dispose();
                new MainFrame(a, service).setVisible(true);
                return;
            }
        } catch (Exception ex) {
            Ui.erreur(this, ex);
            return;
        }

        essais++;
        champMdp.setText("");
        if (essais >= 3) {
            Ui.info(this, "Trop de tentatives. Fermeture.");
            System.exit(0);
        }
        Ui.info(this, "Identifiants incorrects (" + essais + "/3).");
    }
}
