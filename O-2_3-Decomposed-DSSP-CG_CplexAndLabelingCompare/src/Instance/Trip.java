package Instance;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Objects;
//import java.lang.Comparable;

public class Trip implements Comparable<Trip> {
    protected int idOfTrip;
    protected int idOfStartCity;
    protected int idOfEndCity;
    protected double departureTime;
    protected double arrivalTime;

    //here we add the information about the number of vehicle which will be linked together
    protected int nbVehicleNeed;

    public Trip(int idOfTrip, int idOfStartCity, int idOfEndCity, double departureTime, double arrivalTime, int nbCombined) {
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

    public double getDepartureTime() {
        return departureTime;
    }

    public double getArrivalTime() {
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


//    @Override
//    public int compareToByArrivalTime(Trip trip) {
//        if(this.getArrivalTime()> trip.getArrivalTime()){
//            return -1;
//        }
//        else if(this.getArrivalTime()< trip.getArrivalTime()){
//            return 1;
//        }
//        else{
//            if(this.getDepartureTime() > trip.getDepartureTime()){
//                return -1;
//            }
//            else if(this.getDepartureTime() < trip.getDepartureTime()){
//                return 1;
//            }
//            else{
//                return this.idOfTrip - trip.idOfTrip;
//                // if there are two trip which have the same departure and arrival time,
//                // then it will first return the trip with  small id, second with the trip with bigger ID (order)
//                //instead of the +/- result of the id value
//            }
//        }
//    }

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
        Trip l1= new Trip(0,0,1,10.25,11.50,1);
        Trip l2= new Trip(1,1,0,13.00,13.50, 1);
        Trip l3= new Trip(2,2,3,9.50,10.75, 1);
        Trip l4= new Trip(3,0,1,10.25,11.50, 1);
        Trip l5= new Trip(4,1,0,13.00,13.25,1);
        //System.out.println(l1);
        ArrayList<Trip> trips =new ArrayList<>();//initialize a list of type Trip
        trips.add(l1);
        trips.add(l2);
        trips.add(l3);
        trips.add(l4);
        trips.add(l5);
        Collections.sort(trips);//sort the trips
        for(Trip trip : trips){
            System.out.println(trip);//print out the trips after sort
        }
        //trips should be in that order : 2 ; 0 ; 3 ; 4 ; 1
    }
}
