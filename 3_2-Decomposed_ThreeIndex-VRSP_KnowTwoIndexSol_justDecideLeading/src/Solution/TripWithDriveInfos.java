package Solution;

import Instance.Trip;

import java.util.ArrayList;
import java.util.Collections;

public class TripWithDriveInfos extends Trip {
    private  int idOfVehicle;
    private  boolean drivingStatus;

    public TripWithDriveInfos(Trip trip, int idOfVehicle, boolean drivingStatus) {
        super(trip.getIdOfTrip(), trip.getIdOfStartCity(),
                trip.getIdOfEndCity(), trip.getDepartureTime(),
                trip.getArrivalTime(), trip.getNbVehicleNeed());
        this.idOfVehicle = idOfVehicle;
        this.drivingStatus = drivingStatus;
    }

    public int getIdOfVehicle() {
        return idOfVehicle;
    }

    public boolean getDrivingStatus() {
        return drivingStatus;
    }

    @Override
    public String toString() {
        return "TripWithDriveInfos{" +
                "trip_" + idOfTrip +
                ", v_" + idOfVehicle +
                ", driving=" + drivingStatus +
//                ", idOfStartCity=" + idOfStartCity +
//                ", idOfEndCity=" + idOfEndCity +
//                ", departureTime=" + departureTime +
//                ", arrivalTime=" + arrivalTime +
//                ", nbVehicleNeedInThisTrip=" + nbVehicleNeed +
                '}';
    }

    public static void main(String[] args) {

    }
}
