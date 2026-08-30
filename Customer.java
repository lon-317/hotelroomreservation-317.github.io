import java.io.Serializable;

public class Customer implements Serializable {

    private static final long serialVersionUID = 1L;

    private final int id;
    private final String username;
    private final String password;
    private final String fullName;
    private final String phone;
    private final String email;

    public Customer(int id, String username, String password, String fullName, String phone, String email) {
        this.id = id;
        this.username = username;
        this.password = password;
        this.fullName = fullName;
        this.phone = phone;
        this.email = email;
    }

    public int getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getPassword() {
        return password;
    }

    public String getFullName() {
        return fullName;
    }

    public String getPhone() {
        return phone;
    }

    public String getEmail() {
        return email;
    }
}
