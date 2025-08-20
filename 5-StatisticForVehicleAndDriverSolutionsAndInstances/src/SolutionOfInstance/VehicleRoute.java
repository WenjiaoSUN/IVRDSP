package SolutionOfInstance;
import Instance.Trip;
import Instance.Instance;
import Instance.Depot;

import java.util.ArrayList;

public class VehicleRoute {
    private Instance instance;
    private int idVehicle;
    private int nbTrips;
    private int idStartDepot;
    private ArrayList<Trip> trips;
    private int idEndDepot;

    public VehicleRoute(Instance instance, int idVehicle, int nbTrips, int idStartDepot, int idEndDepot){
        this.instance=instance;
        this.idVehicle = idVehicle;
        this.nbTrips=nbTrips;
        this.idStartDepot=idStartDepot;
        this.idEndDepot=idEndDepot;
        this.trips=new ArrayList<>();
    }

    public int getNbTrips(){
        return nbTrips;
    }

    public ArrayList<Trip> getTrips() {
        return trips;
    }

    //the following part is help to check feasibility of solution
    public boolean isTripPresent(Trip trip){
        boolean isTripPresent=false;
        for(int t=0;t<this.trips.size();t++){
            int idTrip=this.trips.get(t).getIdOfTrip();
            if(idTrip==trip.getIdOfTrip()){
                isTripPresent=true;
            }
        }
        return isTripPresent;
    }


    public boolean whetherStartFromThisDepot(Depot depot){
        boolean whetherStartFromThisDepot=false;
        int idDepot=depot.getIdOfDepot();
        if(this.idStartDepot==idDepot){
            whetherStartFromThisDepot=true;
        }
        return whetherStartFromThisDepot;
    }

    public boolean whetherEndAtThisDepot(Depot depot){
        boolean whetherEndAtThisDepot=false;
        int idDepot=depot.getIdOfDepot();
        if(this.idEndDepot==idDepot){
            whetherEndAtThisDepot=true;
        }
        return whetherEndAtThisDepot;
    }

    @Override
    public String toString() {
        return "VehicleRoute{" +
                "Vehicle_" + idVehicle +
                ", nbTrips=" + nbTrips +
                ", idStDepot_" + idStartDepot +
                ", trip_"+ trips +
                ", idEnDepot_" + idEndDepot +
                '}';
    }

    public void addTrip(Trip trip){
        this.trips.add(trip);
    }
}
