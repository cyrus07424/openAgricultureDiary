package models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import play.data.validation.Constraints;

import java.math.BigDecimal;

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

    @Constraints.Min(0)
    @Column(name = "stock_quantity")
    private BigDecimal stockQuantity;

    @Constraints.MaxLength(50)
    @Column(name = "stock_unit")
    private String stockUnit;

    @ManyToOne
    private User user;

    public void update(MyPesticide newData) {
        setPesticideRegistration(newData.getPesticideRegistration());
        setDilution(newData.getDilution());
        setSprayVolume(newData.getSprayVolume());
        setNotes(newData.getNotes());
        setStockQuantity(newData.getStockQuantity());
        setStockUnit(newData.getStockUnit());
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

    /**
     * Human-readable current stock, e.g. "1.5 L". Returns an empty
     * string when no stock quantity has been recorded.
     */
    public String getStockText() {
        if (stockQuantity == null) {
            return "";
        }
        String quantity = stockQuantity.stripTrailingZeros().toPlainString();
        if (stockUnit == null || stockUnit.isBlank()) {
            return quantity;
        }
        return quantity + " " + stockUnit.trim();
    }

    /**
     * Deduct the estimated amount for one application from the
     * recorded stock and persist the result. Returns false (and
     * changes nothing) when no deduction can be computed; see
     * utils.StockDeduction for the conservative rules.
     */
    public boolean deductEstimatedStock() {
        java.util.Optional<BigDecimal> remaining = utils.StockDeduction.quantityAfterUse(
                stockQuantity, stockUnit, dilution, sprayVolume);
        if (remaining.isEmpty()) {
            return false;
        }
        setStockQuantity(remaining.get());
        update();
        return true;
    }

    /**
     * Return the estimated amount for one application to the recorded
     * stock and persist the result; the inverse of
     * {@link #deductEstimatedStock()}, used when a linked work history
     * entry is deleted or edited. Returns false (and changes nothing)
     * when no restoration can be computed.
     */
    public boolean restoreEstimatedStock() {
        java.util.Optional<BigDecimal> restored = utils.StockDeduction.quantityAfterRestore(
                stockQuantity, stockUnit, dilution, sprayVolume);
        if (restored.isEmpty()) {
            return false;
        }
        setStockQuantity(restored.get());
        update();
        return true;
    }

    public BigDecimal getStockQuantity() {
        return stockQuantity;
    }

    public void setStockQuantity(BigDecimal stockQuantity) {
        this.stockQuantity = stockQuantity;
    }

    public String getStockUnit() {
        return stockUnit;
    }

    public void setStockUnit(String stockUnit) {
        this.stockUnit = stockUnit;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }
}
