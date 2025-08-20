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

    public int getIdStartDepot() {
        return idStartDepot;
    }

    public int getIdEndDepot() {
        return idEndDepot;
    }

    public boolean whetherVehicleRouteIsSame(VehicleRoute vehicleRoute){
        boolean whetherRouteSame=true;
        if(this.getNbTrips()!=vehicleRoute.getNbTrips()){
            whetherRouteSame=false;
//            System.out.println("Two vehicle routes have different number of trips");
        }else {
            if(this.getIdStartDepot()!=vehicleRoute.getIdStartDepot()){
                whetherRouteSame=false;
//                System.out.println("two vehicle routes have different starting depots");
            }else {
                if(this.getIdEndDepot()!=vehicleRoute.getIdEndDepot()){
                    whetherRouteSame=false;
//                    System.out.println("two vehicle routes have different ending depots");
                }else {//start compare the trips in the vehicle routes
                    for(int t=0;t<this.getTrips().size();t++){
                        Trip tripInThisVehicleRoute=this.trips.get(t);
                        //check the parameter VehicleRoute whether have the same trip at the same index
                        for (int tt=0; tt<vehicleRoute.getNbTrips();tt++){
                            Trip tripInParameterVehicleRoute=vehicleRoute.getTrips().get(tt);
                            if(tt==t && (!tripInThisVehicleRoute.equals(tripInParameterVehicleRoute))){
                                whetherRouteSame=false;
//                                System.out.println("trip with index_"+t+" in current vehicle route is "+ tripInThisVehicleRoute+
//                                 "is different from the parameter vehicle route"+ tripInParameterVehicleRoute );
                            }
                        }
                    }

                }
            }
        }
        return whetherRouteSame;
    }

    public boolean whetherTwoTripSuccessive_InVehicleRoute(int firstId, int secondId) {
        Boolean whetherTwoTripSuccessiveExistInRoute = false;
        for (int i = 0; i < this.getTrips().size() - 1; i++) {
            if (this.getTrips().get(i).getIdOfTrip() == firstId && this.getTrips().get(i + 1).getIdOfTrip() == secondId) {
                whetherTwoTripSuccessiveExistInRoute = true;
            }
        }
        return whetherTwoTripSuccessiveExistInRoute;
    }

    public int getIdVehicle() {
        return idVehicle;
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
