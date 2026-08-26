import java.io.Serializable;

public class Room implements Serializable {

    private static final long serialVersionUID = 1L;

    private final int id;
    private final String type;
    private final double price;
    private boolean available;

    public Room(int id, String type, double price) {
        this.id = id;
        this.type = type;
        this.price = price;
        this.available = true;
    }

    public int getId() {
        return id;
    }

    public String getType() {
        return type;
    }

    public double getPrice() {
        return price;
    }

    public boolean isAvailable() {
        return available;
    }

    public void setAvailable(boolean available) {
        this.available = available;
    }
}