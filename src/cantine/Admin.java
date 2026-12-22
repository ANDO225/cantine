package cantine;

import java.security.MessageDigest;

public class Admin {
    private int id;
    private String username;
    private String motDePasse; // stocké sous forme hachée (SHA-256)

    public Admin(int id, String username, String motDePasse) {
        this.id = id;
        this.username = username;
        this.motDePasse = motDePasse;
    }

    public int getId() { return id; }
    public String getUsername() { return username; }
    public String getMotDePasse() { return motDePasse; }

    public static String hacher(String texte) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(texte.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (byte b : hash) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            throw new RuntimeException("Erreur de hachage", e);
        }
    }

    @Override
    public String toString() {
        return "Admin [id=" + id + ", username=" + username + "]";
    }
}
