package SolutionOfInstance;

import Instance.Trip;

public class TripWithWorkingStatus extends Trip {
    private boolean whetherDriving;

    public TripWithWorkingStatus(Trip trip, boolean whetherDriving){
        super(trip.getIdOfTrip(),trip.getIdOfStartCity(),trip.getIdOfEndCity(),
                trip.getDepartureTime(),trip.getArrivalTime(),trip.getNbVehicleNeed());
        this.whetherDriving=whetherDriving;
    }

    public boolean isWhetherDriving() {
        return whetherDriving;
    }

    @Override
    public String toString() {
        return "trip_"+idOfTrip+
                " " + whetherDriving ;
    }
}
