import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.util.ArrayList;
import java.util.List;

public class HotelServiceImpl
        extends UnicastRemoteObject
        implements HotelService {

    private final List<Room> rooms;
    private final List<Reservation> reservations;
    private int nextReservationId = 1001;

    public HotelServiceImpl() throws RemoteException {
        rooms = new ArrayList<>();
        reservations = new ArrayList<>();

        rooms.add(new Room(101, "Single", 80000));
        rooms.add(new Room(102, "Double", 150000));
        rooms.add(new Room(103, "Suite", 250000));
        rooms.add(new Room(104, "Single", 80000));
        rooms.add(new Room(105, "Double", 150000));
        rooms.add(new Room(106, "Deluxe", 350000));
    }

    @Override
    public synchronized List<Room> getRooms() throws RemoteException {
        // Fetch logs disabled to keep console clean
        return new ArrayList<>(rooms);
    }

    @Override
    public synchronized List<Reservation> getReservations() throws RemoteException {
        // Fetch logs disabled to keep console clean
        return new ArrayList<>(reservations);
    }

    @Override
    public synchronized Reservation makeReservation(
            String customerName,
            int roomId,
            String checkIn,
            String checkOut) throws RemoteException {

        System.out.println("[RMI SERVER] Action: Reservation requested for "
                + customerName + " (Room " + roomId + ")");

        if (customerName == null || customerName.trim().isEmpty())
            return null;
        if (checkIn == null || checkIn.trim().isEmpty())
            return null;
        if (checkOut == null || checkOut.trim().isEmpty())
            return null;

        for (Room room : rooms) {
            if (room.getId() == roomId) {
                if (!room.isAvailable()) {
                    System.out.println("[RMI SERVER] Failed: Room " + roomId + " is unavailable.");
                    return null;
                }

                room.setAvailable(false);
                Reservation reservation = new Reservation(
                        nextReservationId++,
                        customerName.trim(),
                        roomId,
                        checkIn,
                        checkOut);
                reservations.add(reservation);

                System.out.println("[RMI SERVER] Success: Created Reservation #" + reservation.getId());
                return reservation;
            }
        }

        return null;
    }

    @Override
    public synchronized boolean cancelReservation(int reservationId) throws RemoteException {
        System.out.println("[RMI SERVER] Action: Cancel requested for Reservation #" + reservationId);

        for (int i = 0; i < reservations.size(); i++) {
            Reservation reservation = reservations.get(i);
            if (reservation.getId() == reservationId) {
                int roomId = reservation.getRoomId();
                for (Room room : rooms) {
                    if (room.getId() == roomId) {
                        room.setAvailable(true);
                        break;
                    }
                }
                reservations.remove(i);
                System.out.println("[RMI SERVER] Success: Cancelled Reservation #" + reservationId);
                return true;
            }
        }

        System.out.println("[RMI SERVER] Failed: Reservation #" + reservationId + " not found.");
        return false;
    }
}