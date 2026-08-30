import java.rmi.Remote;
import java.rmi.RemoteException;
import java.util.List;

public interface HotelService extends Remote {

        List<Room> getRooms() throws RemoteException;

        List<Reservation> getReservations() throws RemoteException;

        List<Customer> getCustomers() throws RemoteException;

        List<Reservation> getCustomerReservations(int customerId) throws RemoteException;

        Customer getCustomer(int customerId) throws RemoteException;

        Customer registerCustomer(
                        String username,
                        String password,
                        String fullName,
                        String phone,
                        String email) throws RemoteException;

        Customer loginCustomer(String username, String password) throws RemoteException;

        Reservation makeReservation(
                        int customerId,
                        String customerName,
                        int roomId,
                        String checkIn,
                        String checkOut) throws RemoteException;

        Reservation makeReservation(
                        String customerName,
                        int roomId,
                        String checkIn,
                        String checkOut) throws RemoteException;

        Reservation updateReservationDates(
                        int customerId,
                        int reservationId,
                        String checkIn,
                        String checkOut) throws RemoteException;

        Reservation updateReservationRoom(
                        int customerId,
                        int reservationId,
                        int newRoomId) throws RemoteException;

        boolean cancelReservation(int reservationId) throws RemoteException;
}