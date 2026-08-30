import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class HotelServiceImpl
        extends UnicastRemoteObject
        implements HotelService {

    private final List<Room> rooms;
    private final List<Reservation> reservations;
    private final Map<Integer, Customer> customersById;
    private final Map<String, Customer> customersByUsername;
    private int nextReservationId = 1001;
    private int nextCustomerId = 1;

    public HotelServiceImpl() throws RemoteException {
        rooms = new ArrayList<>();
        reservations = new ArrayList<>();
        customersById = new HashMap<>();
        customersByUsername = new HashMap<>();

        String[] roomTypes = { "Single", "Double", "Deluxe", "Suite", "Presidential Suite" };
        double[] prices = { 80000.0, 150000.0, 250000.0, 350000.0, 500000.0 };

        String[] roomImages = {
                "https://images.unsplash.com/photo-1631049307264-da0ec9d70304?w=500&q=80",
                "https://images.unsplash.com/photo-1590490360182-c33d57733427?w=500&q=80",
                "https://images.unsplash.com/photo-1582719478250-c89cae4dc85b?w=500&q=80",
                "https://images.unsplash.com/photo-1566665797739-1674de7a421a?w=500&q=80",
                "https://images.unsplash.com/photo-1578683010236-d716f9a3f461?w=500&q=80"
        };

        for (int floor = 1; floor <= 5; floor++) {
            for (int roomNum = 1; roomNum <= 10; roomNum++) {
                int roomId = (floor * 100) + roomNum;

                int typeIndex;
                if (roomNum <= 4) {
                    typeIndex = 0;
                } else if (roomNum <= 7) {
                    typeIndex = 1;
                } else if (roomNum <= 9) {
                    typeIndex = 2;
                } else if (floor < 5) {
                    typeIndex = 3;
                } else {
                    typeIndex = 4;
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
    public synchronized List<Customer> getCustomers() throws RemoteException {
        return new ArrayList<>(customersById.values());
    }

    @Override
    public synchronized List<Reservation> getCustomerReservations(int customerId) throws RemoteException {
        List<Reservation> customerReservations = new ArrayList<>();
        for (Reservation reservation : reservations) {
            if (reservation.getCustomerId() == customerId) {
                customerReservations.add(reservation);
            }
        }
        return customerReservations;
    }

    @Override
    public synchronized Customer getCustomer(int customerId) throws RemoteException {
        return customersById.get(customerId);
    }

    @Override
    public synchronized Customer registerCustomer(
            String username,
            String password,
            String fullName,
            String phone,
            String email) throws RemoteException {

        if (username == null || username.trim().isEmpty())
            return null;
        if (password == null || password.trim().isEmpty())
            return null;
        if (fullName == null || fullName.trim().isEmpty())
            return null;
        if (phone == null || phone.trim().isEmpty())
            return null;
        if (email == null || email.trim().isEmpty())
            return null;

        String normalizedUsername = username.trim();
        if (customersByUsername.containsKey(normalizedUsername.toLowerCase())) {
            return null;
        }

        Customer customer = new Customer(
                nextCustomerId++,
                normalizedUsername,
                password,
                fullName.trim(),
                phone.trim(),
                email.trim());

        customersById.put(customer.getId(), customer);
        customersByUsername.put(customer.getUsername().toLowerCase(), customer);
        return customer;
    }

    @Override
    public synchronized Customer loginCustomer(String username, String password) throws RemoteException {
        if (username == null || password == null) {
            return null;
        }

        Customer customer = customersByUsername.get(username.trim().toLowerCase());
        if (customer == null) {
            return null;
        }

        if (customer.getPassword().equals(password)) {
            return customer;
        }

        return null;
    }

    @Override
    public synchronized Reservation makeReservation(
            int customerId,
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
                        customerId,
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
    public synchronized Reservation makeReservation(
            String customerName,
            int roomId,
            String checkIn,
            String checkOut) throws RemoteException {
        return makeReservation(-1, customerName, roomId, checkIn, checkOut);
    }

    @Override
    public synchronized Reservation updateReservationDates(
            int customerId,
            int reservationId,
            String checkIn,
            String checkOut) throws RemoteException {

        if (checkIn == null || checkIn.trim().isEmpty())
            return null;
        if (checkOut == null || checkOut.trim().isEmpty())
            return null;

        for (Reservation reservation : reservations) {
            if (reservation.getId() == reservationId && reservation.getCustomerId() == customerId) {
                reservation.setCheckIn(checkIn.trim());
                reservation.setCheckOut(checkOut.trim());
                System.out.println("[RMI SERVER] Success: Updated Reservation #" + reservationId + " new dates: "
                        + checkIn + " -> " + checkOut);
                return reservation;
            }
        }

        return null;
    }

    @Override
    public synchronized Reservation updateReservationRoom(
            int customerId,
            int reservationId,
            int newRoomId) throws RemoteException {
        if (newRoomId <= 0) {
            return null;
        }

        for (Reservation reservation : reservations) {
            if (reservation.getId() == reservationId && reservation.getCustomerId() == customerId) {
                int oldRoomId = reservation.getRoomId();
                if (oldRoomId == newRoomId) {
                    return reservation;
                }

                Room oldRoom = null;
                Room newRoom = null;

                for (Room room : rooms) {
                    if (room.getId() == oldRoomId) {
                        oldRoom = room;
                    }
                    if (room.getId() == newRoomId) {
                        newRoom = room;
                    }
                }

                if (oldRoom == null || newRoom == null) {
                    return null;
                }

                if (!newRoom.isAvailable() && newRoomId != oldRoomId) {
                    return null;
                }

                oldRoom.setAvailable(true);
                newRoom.setAvailable(false);
                System.out.println("[RMI SERVER] Success: Updated Reservation #" + reservationId + " room to Room " + newRoomId);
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