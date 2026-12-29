package ec.edu.uce.hospitaldia.catalog.application;

/** Thrown when another care unit, active or not, already has the requested name. It is a conflict. */
public class DuplicateCareUnitNameException extends RuntimeException {

    public DuplicateCareUnitNameException(String name, Throwable cause) {
        super("A care unit named '" + name + "' already exists", cause);
    }
}
