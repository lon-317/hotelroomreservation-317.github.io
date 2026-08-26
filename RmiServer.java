import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;

public class RmiServer {

        public static void main(String[] args) {

                try {

                        HotelService service = new HotelServiceImpl();

                        Registry registry = LocateRegistry.createRegistry(1099);

                        registry.rebind(
                                        "HotelService",
                                        service);

                        System.out.println(
                                        "=================================");

                        System.out.println(
                                        " HOTEL RMI SERVER");

                        System.out.println(
                                        " RMI Port: 1099");

                        System.out.println(
                                        " Service: HotelService");

                        System.out.println(
                                        "=================================");

                        System.out.println(
                                        "RMI Server is running...");

                } catch (Exception e) {

                        System.out.println(
                                        "RMI Server Error:");

                        e.printStackTrace();
                }
        }
}