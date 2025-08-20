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

    public boolean whetherTripPresent(Trip trip){
        boolean whetherPresent=false;
        for(int t=0;t<this.vehiclePath.size();t++){
            Trip tripInPath=this.vehiclePath.get(t);
            if(tripInPath.equals(trip)){
                whetherPresent=true;
            }
        }
        return whetherPresent;
    }



    public void setIdOfVehicle(int idOfVehicle) {
        this.idOfVehicle = idOfVehicle;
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
