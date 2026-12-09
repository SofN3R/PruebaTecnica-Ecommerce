package ecommerce.pruebaTecnicaTGS.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "employee")
public class Employee {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_user", nullable = false, unique = true)
    private User user;

    @Column(nullable = false, length = 120)
    private String position;

    @Column(length = 1000)
    private String permissions;

    protected Employee() {
    }

    public Employee(User user, String position, String permissions) {
        this.user = user;
        this.position = position;
        this.permissions = permissions;
    }

    public void update(String position, String permissions) {
        this.position = position;
        this.permissions = permissions;
    }

    public Long getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public String getPosition() {
        return position;
    }

    public String getPermissions() {
        return permissions;
    }
}
