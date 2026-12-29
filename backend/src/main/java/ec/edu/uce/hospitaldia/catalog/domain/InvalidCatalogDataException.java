package ec.edu.uce.hospitaldia.catalog.domain;

/** Thrown when catalog data breaks a rule. The message names the field and is safe to show to users. */
public class InvalidCatalogDataException extends IllegalArgumentException {

    public InvalidCatalogDataException(String message) {
        super(message);
    }
}
