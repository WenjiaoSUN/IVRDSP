package Instance;
import java.util.Objects;

import java.util.ArrayList;
import java.util.Collections;

public class TripWithWorkingStatus {
    private Trip trip;
    private  boolean drivingStatus;

    public TripWithWorkingStatus(Trip trip, boolean drivingStatus) {
      this.trip=trip;
        this.drivingStatus = drivingStatus;
    }

    public int getIdOfTrip(){
        return this.trip.getIdOfTrip();
    }

    public boolean equal(TripWithWorkingStatus tripWithWorkingStatus){
        boolean whetherEqual=false;
        if(this.getIdOfTrip()==tripWithWorkingStatus.getIdOfTrip()
                &&this.getDrivingStatus()==tripWithWorkingStatus.getDrivingStatus()){
            whetherEqual=true;

        }
        return whetherEqual;
    }


    public boolean getDrivingStatus() {
        return drivingStatus;
    }

    @Override
    public String toString() {
        return  trip.getIdOfTrip() +
                " " + drivingStatus;
    }


    //The hashCode() method has also been overridden to ensure that objects that are considered equal have the same hash code.
    // This is important for consistent behavior when using objects in hash-based collections like HashSet or HashMap.
    //With these changes, the intersection operation (retainAll()) will consider the combination of ID and driving status for determining intersection

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof TripWithWorkingStatus)) return false;
        TripWithWorkingStatus that = (TripWithWorkingStatus) o;
        return getIdOfTrip() == that.getIdOfTrip() && drivingStatus == that.drivingStatus;
    }

    @Override
    public int hashCode() {
        return Objects.hash(trip.idOfTrip, drivingStatus);
    }

    public static void main(String[] args) {

    }
}
