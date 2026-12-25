package kg.ecla.techmarket.model;

/** The customer form exactly as typed (untrimmed, unvalidated); {@code CustomerService} checks it. */
public record CustomerInput(String name, String phone, String email, String address) {

    /** Leaves out the values: the default record toString() would print personal data. */
    @Override
    public String toString() {
        return "CustomerInput[personal data hidden]";
    }
}
