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

        String[] roomTypes = { "Single", "Double", "Deluxe", "Suite", "Presidential Suite" };
        double[] prices = { 80000.0, 150000.0, 250000.0, 350000.0, 500000.0 };

        // HD Hotel Room Stock Photos
        String[] roomImages = {
                "https://images.unsplash.com/photo-1631049307264-da0ec9d70304?w=500&q=80", // Single
                "https://images.unsplash.com/photo-1590490360182-c33d57733427?w=500&q=80", // Double
                "https://images.unsplash.com/photo-1582719478250-c89cae4dc85b?w=500&q=80", // Deluxe
                "https://images.unsplash.com/photo-1566665797739-1674de7a421a?w=500&q=80", // Suite
                "https://images.unsplash.com/photo-1578683010236-d716f9a3f461?w=500&q=80" // Presidential
        };

        // Generates 50 rooms across 5 floors (10 rooms per floor: 101-110, 201-210...
        // 501-510)
        for (int floor = 1; floor <= 5; floor++) {
            for (int roomNum = 1; roomNum <= 10; roomNum++) {
                int roomId = (floor * 100) + roomNum;

                int typeIndex;
                if (roomNum <= 4) {
                    typeIndex = 0; // Single
                } else if (roomNum <= 7) {
                    typeIndex = 1; // Double
                } else if (roomNum <= 9) {
                    typeIndex = 2; // Deluxe
                } else if (floor < 5) {
                    typeIndex = 3; // Suite
                } else {
                    typeIndex = 4; // Presidential Suite
                }

                rooms.add(new Room(roomId, roomTypes[typeIndex], prices[typeIndex], floor, roomImages[typeIndex]));
            }
        }
    }

    @Override
    public synchronized List<Room> getRooms() throws RemoteException {
        return new ArrayList<>(rooms);
    }

    @Override
    public synchronized List<Reservation> getReservations() throws RemoteException {
        return new ArrayList<>(reservations);
    }

    @Override
    public synchronized Reservation makeReservation(
            String customerName,
            int roomId,
            String checkIn,
            String checkOut) throws RemoteException {

        System.out.println("[RMI SERVER] Action: Reservation requested for " + customerName + " (Room " + roomId + ")");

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