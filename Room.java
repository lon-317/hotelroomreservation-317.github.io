import java.io.Serializable;

public class Room implements Serializable {

    private static final long serialVersionUID = 1L;

    private final int id;
    private final String type;
    private final double price;
    private final int floor;
    private final String imageUrl;
    private boolean available;

    public Room(int id, String type, double price, int floor, String imageUrl) {
        this.id = id;
        this.type = type;
        this.price = price;
        this.floor = floor;
        this.imageUrl = imageUrl;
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

    public int getFloor() {
        return floor;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public boolean isAvailable() {
        return available;
    }

    public void setAvailable(boolean available) {
        this.available = available;
    }
}