package Solution;

import Instance.Trip;

import java.util.ArrayList;
import java.util.Collections;

public class TripWithWorkingStatus extends Trip {

    private boolean whetherDriving;

    public TripWithWorkingStatus(Trip trip, boolean whetherDriving) {
        super(trip.getIdOfTrip(), trip.getIdOfStartCity(),
                trip.getIdOfEndCity(), trip.getDepartureTime(),
                trip.getArrivalTime(), trip.getNbVehicleNeed());

        this.whetherDriving = whetherDriving;
    }


    public boolean getWhetherDriving() {
        return whetherDriving;
    }

    @Override
    public String toString() {
        return "TripWithWorkingStatus{" +
                "trip_" + idOfTrip +
                ", whether driving=" + whetherDriving +
                '}';
    }

    public static void main(String[] args) {

    }
}

