package Instance;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Objects;

public class Trip implements Comparable<Trip> {
    protected int idOfTrip;
    protected int idOfStartCity;
    protected int idOfEndCity;
    protected int departureTime;
    protected int arrivalTime;

    //here we add the information about the number of vehicle which will be linked together
    protected int nbVehicleNeed;

    public Trip(int idOfTrip, int idOfStartCity, int idOfEndCity, int departureTime, int arrivalTime, int nbCombined) {
        this.idOfTrip = idOfTrip;
        this.idOfStartCity = idOfStartCity;
        this.idOfEndCity = idOfEndCity;
        this.departureTime = departureTime;
        this.arrivalTime = arrivalTime;
        this.nbVehicleNeed = nbCombined;
    }

    public int getIdOfStartCity() {
        return idOfStartCity;
    }

    public int getIdOfEndCity() {
        return idOfEndCity;
    }

    public int getDepartureTime() {
        return departureTime;
    }

    public int getArrivalTime() {
        return arrivalTime;
    }

    public int getIdOfTrip() {
        return idOfTrip;
    }

    public int getNbVehicleNeed(){return nbVehicleNeed;}

    @Override
    public String toString() {
        return "Trip{" +
                "trip_" + idOfTrip +
//                ", StartCity_" + idOfStartCity +
//                ", EndCity_" + idOfEndCity +
//                ", depTime=" + departureTime +
//                ", arrTime=" + arrivalTime +
//                ", nbVehicleNeedInThisTrip=" + nbVehicleNeedInThisTrip +
                '}';
    }


    @Override
    public int compareTo(Trip trip) {
        if(this.getDepartureTime()< trip.getDepartureTime()){
            return -1;
        }
        else if(this.getDepartureTime()> trip.getDepartureTime()){
            return 1;
        }
        else{
            if(this.getArrivalTime()< trip.getArrivalTime()){
                return -1;
            }
            else if(this.getArrivalTime()> trip.getArrivalTime()){
                return 1;
            }
            else{
                return this.idOfTrip - trip.idOfTrip;
                // if there are two trip which have the same departure and arrival time,
                // then it will first return the trip with  small id, second with the trip with bigger ID (order)
                //instead of the +/- result of the id value
            }
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Trip)) return false;
        Trip trip = (Trip) o;
        return this.getIdOfTrip() == trip.getIdOfTrip();//if the trip id is same it will return ture;
    }

    @Override
    public int hashCode() {
        return Objects.hash(getIdOfTrip());//just return a integer value
    }


        public static void main(String[] args) {

    }
}
