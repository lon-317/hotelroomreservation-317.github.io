import java.rmi.Remote;
import java.rmi.RemoteException;
import java.util.List;

public interface HotelService extends Remote {

        List<Room> getRooms() throws RemoteException;

        List<Reservation> getReservations() throws RemoteException;

        Reservation makeReservation(
                        String customerName,
                        int roomId,
                        String checkIn,
                        String checkOut) throws RemoteException;

        boolean cancelReservation(int reservationId)
                        throws RemoteException;
}