package Solution;

import Instance.Instance;
import Instance.Trip;

import java.io.FileNotFoundException;
import java.io.PrintWriter;
import java.util.ArrayList;

public class Routes {
    private Instance instance;

    private ArrayList<PathForVehicle> pathForVehicles;

    public Routes(Instance instance){
        this.instance=instance;

        this.pathForVehicles =new ArrayList<PathForVehicle>();
    }

    public ArrayList<PathForVehicle> getRoutes() {
        return this.pathForVehicles;
    }
    public void addRoute(PathForVehicle pathForVehicle){
        this.pathForVehicles.add(pathForVehicle);
    }

    public double getFixedCostForAllVehiclesInPlanning() {
        return  this.instance.getFixedCostForVehicle()*this.pathForVehicles.size();
    }

    public double getIdleTimeCostOfAllVehiclesInPlanning(){
        double cost=0;
        for(int r=0;r<this.pathForVehicles.size();r++){
            cost=cost+this.pathForVehicles.get(r).getIdleTimeCostOfVehiclePath();
        }
        return cost;
    }

    public double getTotalCost(){
        return this.getFixedCostForAllVehiclesInPlanning()+this.getIdleTimeCostOfAllVehiclesInPlanning();
    }

    public ArrayList<PathForVehicle> getPathForVehicles() {
        return pathForVehicles;
    }

    public int getIdVehicleFirstPresentTrip(Trip trip){
        int idVehiclePerformTrip=Integer.MAX_VALUE;
        for(int p=0;p<this.pathForVehicles.size();p++){
            PathForVehicle pathForVehicle=this.pathForVehicles.get(p);
            boolean whetherPresent=pathForVehicle.whetherTripPresent(trip);
            if(whetherPresent){
                idVehiclePerformTrip=pathForVehicle.getIdOfVehicle();
                break;
            }
        }
        return idVehiclePerformTrip;
    }

    public void printInfile(String fileName) {
        PrintWriter writer;
        try {
            writer = new PrintWriter(fileName);
            writer.println("// The mini cost:" + this.getTotalCost() + " The fixed cost for vehicle:" + this.getFixedCostForAllVehiclesInPlanning());

            writer.println("//The idle cost for vehicle:" + this.getIdleTimeCostOfAllVehiclesInPlanning());

            for (int r=0;r< this.pathForVehicles.size();r++) {
                writer.println("vehicle " +r +" "+ this.pathForVehicles.get(r));
            }

            writer.close();
        } catch (FileNotFoundException e) {
            e.printStackTrace();
        }

    }


    @Override
    public String toString() {

        String s="Route"+"\n";

        for (PathForVehicle pathForVehicle: this.pathForVehicles) {
            s+=pathForVehicle+"\n";

            }
        return s;
    }
}
