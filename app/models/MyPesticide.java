package models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import play.data.validation.Constraints;

/**
 * A user's own pesticide definition: one entry of the pesticide
 * registration master combined with the dilution and spray volume
 * the user actually applies on their farm.
 */
@Entity
@Table(name = "my_pesticide")
public class MyPesticide extends BaseModel {

    private static final long serialVersionUID = 1L;

    @Constraints.Required
    @ManyToOne
    private PesticideRegistration pesticideRegistration;

    @Constraints.Required
    @Constraints.MaxLength(255)
    private String dilution;

    @Constraints.MaxLength(255)
    @Column(name = "spray_volume")
    private String sprayVolume;

    @Constraints.MaxLength(1000)
    private String notes;

    @ManyToOne
    private User user;

    public void update(MyPesticide newData) {
        setPesticideRegistration(newData.getPesticideRegistration());
        setDilution(newData.getDilution());
        setSprayVolume(newData.getSprayVolume());
        setNotes(newData.getNotes());
        setUser(newData.getUser());
        update();
    }

    /**
     * Short label used in selection lists: the pesticide name of the
     * master entry together with this definition's dilution.
     */
    public String getDisplayLabel() {
        String name = pesticideRegistration != null && pesticideRegistration.getPesticideName() != null
                ? pesticideRegistration.getPesticideName()
                : "";
        if (dilution == null || dilution.isEmpty()) {
            return name;
        }
        return name + " (" + dilution + ")";
    }

    public PesticideRegistration getPesticideRegistration() {
        return pesticideRegistration;
    }

    public void setPesticideRegistration(PesticideRegistration pesticideRegistration) {
        this.pesticideRegistration = pesticideRegistration;
    }

    public String getDilution() {
        return dilution;
    }

    public void setDilution(String dilution) {
        this.dilution = dilution;
    }

    public String getSprayVolume() {
        return sprayVolume;
    }

    public void setSprayVolume(String sprayVolume) {
        this.sprayVolume = sprayVolume;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }
}
