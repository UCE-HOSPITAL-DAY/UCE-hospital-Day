package ec.edu.uce.hospitaldia.scheduling.domain;

/** Thrown when a slot does not start on the common 15-minute grid. */
public class SlotOffGridException extends IllegalArgumentException {

    public SlotOffGridException(String message) {
        super(message);
    }
}
