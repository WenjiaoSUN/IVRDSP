package Solution;

import Instance.Instance;

import java.io.FileNotFoundException;
import java.io.PrintWriter;
import java.util.ArrayList;

public class Routes {
    private Instance instance;
    private Schedules schedules;
    private ArrayList<VehicleRoute> routesForVehicles;

    public Routes(Instance instance, Schedules schedules){
        this.instance=instance;
        this.schedules=schedules;
        this.routesForVehicles =new ArrayList<VehicleRoute>();
    }

    public ArrayList<VehicleRoute> getRoutes() {
        return this.routesForVehicles;
    }
    public void addRoute(VehicleRoute vehicleRoute){
        this.routesForVehicles.add(vehicleRoute);
    }

    public double getFixedCostForAllVehiclesInPlanning() {
        return  this.instance.getFixedCostForVehicle()*this.routesForVehicles.size();
    }

    public double getIdleTimeCostOfAllVehiclesInPlanning(){
        double cost=0;
        for(int r=0;r<this.routesForVehicles.size();r++){
            cost=cost+this.routesForVehicles.get(r).getIdleTimeCostOfVehiclePath();
        }
        return cost;
    }

    public double getTotalCost(){
        return this.getFixedCostForAllVehiclesInPlanning()+this.getIdleTimeCostOfAllVehiclesInPlanning();
    }

    public int getNbVehicleInSolution(){
        return this.getRoutes().size();
    }


    public void printInfile(String fileName) {
        PrintWriter writer;
        try {
            writer = new PrintWriter(fileName);
            writer.println("// The mini cost:" + this.getTotalCost() + " The fixed cost for vehicle:" + this.getFixedCostForAllVehiclesInPlanning());

            writer.println("//The idle cost for vehicle:" + this.getIdleTimeCostOfAllVehiclesInPlanning());

            for (int r=0;r< this.routesForVehicles.size();r++) {
                writer.println("vehicle " +r +" "+ this.routesForVehicles.get(r));
            }

            writer.close();
        } catch (FileNotFoundException e) {
            e.printStackTrace();
        }

    }


    @Override
    public String toString() {
        String s="VehicleRoute"+"\n";
        for (VehicleRoute vehicleRoute : this.routesForVehicles) {
            s+= vehicleRoute +"\n";
        }
        return s;
    }
}
