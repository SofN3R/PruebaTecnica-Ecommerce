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
@Table(name = "customer")
public class Customer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_user", nullable = false, unique = true)
    private User user;

    @Column(length = 120)
    private String city;

    @Column(length = 255)
    private String address;

    @Column(name = "frequent_customer", nullable = false)
    private boolean frequentCustomer;

    protected Customer() {
    }

    public Customer(User user, String city, String address) {
        this.user = user;
        this.city = city;
        this.address = address;
        this.frequentCustomer = false;
    }

    public void update(String city, String address) {
        this.city = city;
        this.address = address;
    }

    public void refreshFrequentCustomer(boolean frequentCustomer) {
        this.frequentCustomer = frequentCustomer;
    }

    public Long getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public String getCity() {
        return city;
    }

    public String getAddress() {
        return address;
    }

    public boolean isFrequentCustomer() {
        return frequentCustomer;
    }
}
