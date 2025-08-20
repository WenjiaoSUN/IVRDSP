package Solution;

import Instance.Instance;
import Instance.Trip;

import java.util.ArrayList;

public class VehicleRoute {


    //This file describes one example path for one aircraft
    private Instance instance;

    private int idVehicle;
    private ArrayList<Trip> route;

    public VehicleRoute(Instance instance, int idVehicle) {
        this.instance = instance;
        this.route = new ArrayList<>();
    }

    public ArrayList<Trip> getTripsInPath() {
        return route;
    }

    public Trip getTrip(int idOfTrip) {
        return this.route.get(idOfTrip);
    }

    public void addTripInVehicleRoute(Trip trip) {
        this.route.add(trip);
    }

    public int getIdOfStartDepot() {
        int idStartDepot = Integer.MAX_VALUE;
        for (int i = 0; i < instance.getNbDepots(); i++) {
            int idOfCityAsDepot = instance.getDepot(i).getIdOfCityAsDepot();
            int idOfFirstCityInPath = this.route.get(0).getIdOfStartCity();
            if (idOfCityAsDepot == idOfFirstCityInPath) {
                idStartDepot = instance.getDepot(i).getIdOfDepot();
                break;
            }
        }
        return idStartDepot;
    }

    public int getIdOfEndingDepot() {
        int idEndingDepot = Integer.MAX_VALUE;
        for (int i = 0; i < instance.getNbDepots(); i++) {
            int idOfCityAsDepot = instance.getDepot(i).getIdOfCityAsDepot();
            int idOfLastCityInPath = this.route.get(route.size() - 1).getIdOfEndCity();
            if (idOfCityAsDepot == idOfLastCityInPath) {
                idEndingDepot = instance.getDepot(i).getIdOfDepot();
                break;
            }
        }
        return idEndingDepot;
    }


    public double getIdleTimeCostOfVehiclePath() {
        double cost = 0;
        for (int i = 0; i < this.route.size() - 1; i++) {
            int idOfFormerTrip = this.route.get(i).getIdOfTrip();
            int idOfLatterTrip = this.route.get(i + 1).getIdOfTrip();
            if (this.instance.getIdleTimeCostForVehicle(idOfFormerTrip, idOfLatterTrip) < Double.MAX_VALUE) {
                cost = cost + this.instance.getIdleTimeCostForVehicle(idOfFormerTrip, idOfLatterTrip);
                cost = Math.round(100.0 * cost) / 100.0;
            } else {
                System.out.println("ERROR !!!! method getCostOfPathForVehicle in class PathForVehicle");
                System.out.println("idOfFormerTrip = " + idOfFormerTrip);
                System.out.println("idOfLatterTrip = " + idOfLatterTrip);
            }
        }
        return cost;
    }


    /**
     * This is the last part, which is to check whether the path is feasible 1,2,3 steps ; In the meantime to create the basic some
     * when we set a cost, the arc has exist, so we already consider the min-plan time, it don't need to check? Yes because we give the arc
     * 1.check the leg is  start and the end are satified for each the aircraft and crew?// We dont need now I think
     * 2.check if the path, the every former leg destination == the latter origin?
     * if(this.instance.getLeg(i).getDestination().equals(this.instance.getLeg(j).getOrigin()))
     * 3.cost is correct be compute?
     * <p>
     * ps:In order to check all the leg has been visited, we need a method to tell us whether it has been showed in this path
     */
    //Here is different
    public boolean isFeasible(boolean verbose) {
        // verbose is to remind us whether to give a hint of the result of Feasible
        boolean feas = true;
        //2.judge whether leg can be connected as a path for the aircraft
        for (int i = 0; i < this.route.size() - 1; i++) {
            int idOfEndCityCurrent = this.route.get(i).getIdOfEndCity();
            int idOfStartCityNext = this.route.get(i + 1).getIdOfStartCity();
            if (idOfEndCityCurrent != (idOfStartCityNext)) {
                feas = false;
                // if unfeasible, then whether it output the reason?-------------------it decide on verbose
                if (verbose) {
                    System.out.println(" For the vehicle "
                            + " the destination city of trip_ " + i + "is " + this.route.get(i).getIdOfEndCity()
                            + " isn't the origin city of the trip" + (i + 1) + "is " + this.route.get(i + 1).getIdOfStartCity());
                }
            }

        }
        //3.cost is correct be compute?
        if (this.getIdleTimeCostOfVehiclePath() == Double.MAX_VALUE) {
            feas = false;
            if (verbose) {
                System.out.println("The cost of this vehicle" + " trip is greater than the normal value.");
            }
        }
        return feas;
    }

    /**
     * ps: preparing for the class "solution"
     * this is to help to judge whether the solution is feasible considering the driver short connection time case
     */
    public boolean areConsecutiveInPathOfVehicle(Trip lFirst, Trip lSecond) {
        for (int i = 0; i < this.route.size() - 1; i++) {
            if (this.route.get(i).equals(lFirst)
                    && this.route.get(i + 1).equals(lSecond)) {
                return true;
            }
        }
        return false;
    }

    /**
     * ps:In order to check all the trip has been visited in the class "solution"
     * we need a method to tell us whether it has been showed in this path
     */

    public boolean isPresentInPath(Trip trip) {
        for (int i = 0; i < this.route.size(); i++) {
            if (this.route.get(i).equals(trip)) {
                return true;
            }
        }
        return false;
    }

    public boolean whetherTwoTripSuccessive(int firstId, int secondId) {
        boolean whetherTwoTripSuccessiveExistInRoute = false;
        for (int i = 0; i < this.route.size() - 1; i++) {
            if (this.route.get(i).getIdOfTrip() == firstId && this.route.get(i + 1).getIdOfTrip() == secondId) {
                whetherTwoTripSuccessiveExistInRoute = true;
            }
        }
        return whetherTwoTripSuccessiveExistInRoute;
    }

    public boolean whetherPresent(int idTrip){
        boolean whetherPresent=false;
        for(int i=0;i<this.route.size();i++){
            int idTripInRoute=this.route.get(i).getIdOfTrip();
            if(idTripInRoute==idTrip){
                whetherPresent=true;
                break;
            }
        }
        return whetherPresent;
    }

    public int getIdVehicle() {
        return idVehicle;
    }

    public void setIdVehicle(int idVehicle) {
        this.idVehicle = idVehicle;
    }

    @Override
    public String toString() {
        //iDVehicle; nbTrips; idStartDepot; Arraylist of [trip id]; idEndDepot
        String s = "idVehicle=" + this.getIdVehicle() + ", nbTrips=" + route.size() + ", idStartDepot=" + this.getIdOfStartDepot() + ", trips: ";
        for (int i = 0; i < route.size(); i++) {
            s += " " + route.get(i).getIdOfTrip();
        }
        s += ", idEndDepot=" + this.getIdOfEndingDepot();
        return s;
//

    }


}
