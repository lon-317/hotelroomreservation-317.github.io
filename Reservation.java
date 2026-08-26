import java.io.Serializable;

public class Reservation implements Serializable {

    private static final long serialVersionUID = 1L;

    private final int id;
    private final String customerName;
    private final int roomId;
    private final String checkIn;
    private final String checkOut;

    public Reservation(
            int id,
            String customerName,
            int roomId,
            String checkIn,
            String checkOut) {

        this.id = id;
        this.customerName = customerName;
        this.roomId = roomId;
        this.checkIn = checkIn;
        this.checkOut = checkOut;
    }

    public int getId() {
        return id;
    }

    public String getCustomerName() {
        return customerName;
    }

    public int getRoomId() {
        return roomId;
    }

    public String getCheckIn() {
        return checkIn;
    }

    public String getCheckOut() {
        return checkOut;
    }
}