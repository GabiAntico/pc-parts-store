package io.github.gabiantico.pcpartsstore.order.domain;

/** Where an order goes, in Argentina. {@code line2} (a floor, an apartment) is optional. */
public record ShippingAddress(String line1, String line2, String city, String province, String postalCode) {

    public ShippingAddress {
        if (isBlank(line1) || isBlank(city) || isBlank(province) || isBlank(postalCode)) {
            throw new IllegalArgumentException("An address has a street, a city, a province and a postal code");
        }
        line2 = isBlank(line2) ? null : line2;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
