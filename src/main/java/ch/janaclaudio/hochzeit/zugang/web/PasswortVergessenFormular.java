package ch.janaclaudio.hochzeit.zugang.web;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Formular „Passwort vergessen“; die Adresse wird beim Binden getrimmt. */
public class PasswortVergessenFormular {

    @NotBlank
    @Email
    @Size(max = 254)
    private String email;

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email == null ? null : email.strip();
    }
}
