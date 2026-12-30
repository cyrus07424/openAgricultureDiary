package forms;

import play.data.validation.Constraints;

public class AccountDeleteForm {

    @Constraints.Required
    private String email;

    public AccountDeleteForm() {
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }
}
