package Solution;

import Instance.Instance;
import Instance.InstanceReader;
import Instance.Trip;

import java.util.ArrayList;

//This file describes one example path for one aircraft

public class PathForVehicle {
    private Instance instance;
    private int idOfVehicle;
    private ArrayList<Trip> vehiclePath;
    public PathForVehicle(Instance instance, int idOfVehicle){
        this.instance=instance;
        this.idOfVehicle=idOfVehicle;
        this.vehiclePath =new ArrayList<>();
    }

    public ArrayList<Trip> getTripsInPath() {
        return vehiclePath;
    }

    public Trip getTrip(int idOfTrip) {
        return this.vehiclePath.get(idOfTrip);
    }

    public void addTripInVehiclePath(Trip trip) {
        this.vehiclePath.add(trip);
    }

    public int getIdOfStartDepot(){
        int idStartDepot = Integer.MAX_VALUE;
        for(int i=0; i<instance.getNbDepots();i++){
           int  idOfCityAsDepot =instance.getDepot(i).getIdOfCityAsDepot();
            int idOfFirstCityInPath=this.vehiclePath.get(0).getIdOfStartCity();
            if(idOfCityAsDepot==idOfFirstCityInPath){
                idStartDepot=instance.getDepot(i).getIdOfDepot();
                break;
            }
        }
       return idStartDepot;
    }

    public int getIdOfEndingDepot(){
        int idEndingDepot = Integer.MAX_VALUE;
        for(int i=0; i<instance.getNbDepots();i++){
            int  idOfCityAsDepot =instance.getDepot(i).getIdOfCityAsDepot();
            int idOfLastCityInPath=this.vehiclePath.get(vehiclePath.size()-1).getIdOfEndCity();
            if(idOfCityAsDepot==idOfLastCityInPath){
                idEndingDepot=instance.getDepot(i).getIdOfDepot();
                break;
            }
        }
        return idEndingDepot;
    }


    public int getIdOfVehicle() {
        return idOfVehicle;
    }

    private Trip getLastTrip() {
        return this.vehiclePath.get(this.vehiclePath.size() - 1);
    }

    private Trip getFirstTrips() {
        return this.vehiclePath.get(0);
    }

    public double getIdleTimeCostOfVehiclePath() {
        double cost = 0;
        for (int i = 0; i < this.vehiclePath.size() -1; i++) {
            int idOfFormerTrip = this.vehiclePath.get(i).getIdOfTrip();
            int idOfLatterTrip = this.vehiclePath.get(i + 1).getIdOfTrip();
            if (this.instance.getIdleTimeCostForVehicle(idOfFormerTrip, idOfLatterTrip) <Double.MAX_VALUE) {
                cost = cost + this.instance.getIdleTimeCostForVehicle(idOfFormerTrip, idOfLatterTrip);
                cost=Math.round(100.0* cost) / 100.0;
            } else {
                System.out.println("ERROR !!!! method getCostOfPathForVehicle in class PathForVehicle");
                System.out.println("vehicle id: "+ this.idOfVehicle);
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
        for (int i = 0; i < this.vehiclePath.size() - 1; i++) {
            int idOfEndCityCurrent = this.vehiclePath.get(i).getIdOfEndCity();
            int idOfStartCityNext = this.vehiclePath.get(i + 1).getIdOfStartCity();
            if (idOfEndCityCurrent!=(idOfStartCityNext)) {
                feas = false;
                // if unfeasible, then whether it output the reason?-------------------it decide on verbose
                if (verbose) {
                    System.out.println(" For the vehicle " + idOfVehicle
                            + " the destination city of trip_ "+i +"is "+ this.vehiclePath.get(i).getIdOfEndCity()
                            + " isn't the origin city of the trip"+(i+1)+"is " + this.vehiclePath.get(i + 1).getIdOfStartCity());
                }
            }

        }
        //3.cost is correct be compute?
        if (this.getIdleTimeCostOfVehiclePath() == Double.MAX_VALUE) {
            feas = false;
            if (verbose) {
                System.out.println("The cost of this vehicle" + this.idOfVehicle + " trip is greater than the normal value.");
            }
        }
        return feas;
    }

    /**
     * ps: preparing for the class "solution"
     * this is to help to judge whether the solution is feasible considering the driver short connection time case
     */
    public boolean areConsecutiveInPathOfVehicle(Trip lFirst, Trip lSecond) {
        for (int i = 0; i < this.vehiclePath.size() - 1; i++) {
            if (this.vehiclePath.get(i).equals(lFirst)
                    && this.vehiclePath.get(i + 1).equals(lSecond)) {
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
        for (int i = 0; i < this.vehiclePath.size(); i++) {
            if (this.vehiclePath.get(i).equals(trip)) {
                return true;
            }
        }
        return false;
    }




    @Override
    public String toString() {
        //iDVehicle; nbTrips; idStartDepot; Arraylist of [trip id]; idEndDepot
        String s = idOfVehicle +" "+vehiclePath.size()+" "+this.getIdOfStartDepot();
        for(int i=0;i<vehiclePath.size();i++){
            s+=" "+ vehiclePath.get(i).getIdOfTrip();
        }
        s+=" "+ this.getIdOfEndingDepot();
        return s;

    }

    public static void main(String[] args) {
        InstanceReader reader = new InstanceReader("inst_nbCity05_Size180_Day2_nbTrips200_combPer0.1.txt");
        Instance instance = reader.readFile();



        // boolean isPresent = pathForAircraft.isPresentInPathOfAircraft(instance.getLeg(2));

        //System.out.println("The path for the second vehicle is feasible: true? " + feasible7+"id"+pathForVehicle7.getIdOfVehicle());

    }




}
