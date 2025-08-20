package Solution;

import Instance.Instance;
import Instance.Trip;

import java.util.ArrayList;

//This file describes one example path for the one crew

public class PathForDriver {
    private Instance instance;
    private int idOfDriver;

    private ArrayList<TripWithDriveInfos> driverPath;

    public PathForDriver(Instance instance, int idOfDriver) {
        this.instance = instance;
        this.idOfDriver = idOfDriver;
        this.driverPath = new ArrayList<TripWithDriveInfos>();

    }
    public int getIdOfDriver() {
        return idOfDriver;
    }

    public void addTripInDriverPath(TripWithDriveInfos trip) {
        this.driverPath.add(trip);
    }
    public ArrayList<TripWithDriveInfos> getDriverPath() {
        return driverPath;
    }

    public Trip getTripFromDriverPath(int idOfTrip){
        return this.driverPath.get(idOfTrip);
    }


    public double getIdleTimeCostOfDriverPath() {
        double idleTimeCost = 0;
        for (int i = 0; i < this.driverPath.size() - 1; i++) {
            int idOfFormerTrip = this.driverPath.get(i).getIdOfTrip();
            int idOfLatterTrip = this.driverPath.get(i + 1).getIdOfTrip();
            if (this.instance.getIdleTimeCostForDriver(idOfFormerTrip, idOfLatterTrip) <Double.MAX_VALUE) {
                idleTimeCost = idleTimeCost + this.instance.getIdleTimeCostForDriver(idOfFormerTrip, idOfLatterTrip);
                idleTimeCost= Math.round(100.0*idleTimeCost) / 100.0;
            } else {
                System.out.println("ERROR !!! The method of getIdleTimeCostForDriver");
                System.out.println("idOfFormerTrip = " + idOfFormerTrip);
                System.out.println("idOfLatterTrip = " + idOfLatterTrip);
            }
        }
        return idleTimeCost;
    }

    public double getTotalWorkingTime(){
        TripWithDriveInfos tripWithDriveInfosFirst= this.driverPath.get(0);
        TripWithDriveInfos tripWithDriveInfosLast= this.driverPath.get(this.driverPath.size()-1);
        double startWorkingTime=tripWithDriveInfosFirst.getDepartureTime();
        double endWorkingTime=tripWithDriveInfosLast.getArrivalTime();
        double totalWorkingTimeInThisShift=endWorkingTime-startWorkingTime;
        return totalWorkingTimeInThisShift;
    }

    public double getTotalDrivingTime(){
        double totalDrivingTimeInThisShift =0;
        for(int i=0;i<this.driverPath.size();i++){
            TripWithDriveInfos tripWithDriveInfos = this.driverPath.get(i);
            if(tripWithDriveInfos.getDrivingStatus()==true){
                double departureTimeOfThisTrip = tripWithDriveInfos.getDepartureTime();
                double arrivalTimeOfThisTrip= tripWithDriveInfos.getArrivalTime();
                totalDrivingTimeInThisShift=totalDrivingTimeInThisShift+arrivalTimeOfThisTrip-departureTimeOfThisTrip;

            }
        }

        return totalDrivingTimeInThisShift;
    }



    public double getConnectionTimeInPathForDriver(int idOfFormerTrip) {
        int idOfCurrentTrip = idOfFormerTrip + 1;
        Trip formerTrip = this.driverPath.get(idOfFormerTrip);
        Trip currentTrip = this.driverPath.get(idOfCurrentTrip);
        if (formerTrip.getIdOfEndCity() == (currentTrip.getIdOfStartCity()))
            return currentTrip.getDepartureTime() - formerTrip.getArrivalTime();
        else
            return Double.MAX_VALUE;
    }


    public int getIdOfStartDepot(){
        int idStartDepot = Integer.MAX_VALUE;
        for(int i=0; i<instance.getNbDepots();i++){
            int  idOfCityAsDepot =instance.getDepot(i).getIdOfCityAsDepot();
            int idOfFirstCityInPath=this.driverPath.get(0).getIdOfStartCity();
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
            int idOfLastCityInPath=this.driverPath.get(driverPath.size()-1).getIdOfEndCity();
            if(idOfCityAsDepot==idOfLastCityInPath){
                idEndingDepot=instance.getDepot(i).getIdOfDepot();
                break;
            }
        }
        return idEndingDepot;
    }


    /**
     * This is the last part, which is help check the path is feasible 1,2,3 steps
     * 0.when we set a cost, the arc has exist, so we already consider the min-plan time, it don't need to check?
     * 1.check if the path, the every former leg destination == the latter origin?
     * if(this.instance.getLeg(i).getDestination().equals(this.instance.getLeg(j).getOrigin()))
     * 2.check the start and the end are satified for each the aircraft and crew?
     * 3.cost
     */

    public boolean isPathFeasible(boolean verbose) {
        // verbose is to remind us whether to give a hint of the result of Feasible
        boolean feas = true;
        //1.judge whether the start and end is satisfied for the Driver

        if (this.driverPath.get(0).getIdOfStartCity() != this.instance.getDepot(this.instance.getDriver(idOfDriver).getIdOfStartDepot()).getIdOfCityAsDepot()) {
            feas = false;
            if (verbose)
                System.out.println("The origin of this path is not satisfied the driver pre-designed starting depot:" + this.instance.getDriver(idOfDriver).getIdOfStartDepot());
        }
        if (this.driverPath.get(this.driverPath.size() - 1).getIdOfEndCity() != (this.instance.getDepot(this.instance.getDriver(idOfDriver).getIdOfEndDepot()).getIdOfCityAsDepot())) {
            feas = false;
            if (verbose) {
                System.out.println("The destination of this path is not satisfied the driver pre-designed ending depot: " + this.instance.getDriver(idOfDriver).getIdOfEndDepot());
            }
        }
        //2.judge whether a trip can be connected as a path for the crew
        for (int i = 0; i < this.driverPath.size() - 1; i++) {
            int idOfEndCityOfFormerTrip = this.driverPath.get(i).getIdOfEndCity();
            int idOfStartCityOfCurrentTrip = this.driverPath.get(i).getIdOfStartCity();
            if (idOfEndCityOfFormerTrip != idOfStartCityOfCurrentTrip) {
                feas = false;
                if (verbose) {
                    System.out.println("For the driver " + this.instance.getDriver(idOfDriver) + ", the destination city of trip " + this.driverPath.get(i).getIdOfEndCity()
                            + " isn't the origin city of the trip " + driverPath.get(i + 1).getIdOfStartCity());
                }
            }
        }

        //3.cost is correct be compute?
        if (this.getIdleTimeCostOfDriverPath() == Double.MAX_VALUE) {
            feas = false;
            if (verbose) {
                System.out.println("The cost is greater than the normal value.");
            }
        }
        return feas;
    }



    public boolean areTripsConsecutiveInPath(Trip first, Trip second) {
        int posFirst = this.positionInPathOfCrew(first);
        int posSecond = this.positionInPathOfCrew(second);
        if (posFirst == Integer.MAX_VALUE
                || posSecond == Integer.MAX_VALUE) {
            return false;
        }
        if (posFirst + 1 == posSecond) {
            return true;
        }
        return false;
    }


    public int positionInPathOfCrew(Trip trip) {
        for (int i = 0; i < this.driverPath.size(); i++)
            if (this.driverPath.get(i).equals(trip)) {
                return i;
            }
        return Integer.MAX_VALUE;
    }



    //here is the comment part
    public boolean isPresentInPath(Trip trip) {
        for (int i = 0; i < this.driverPath.size(); i++) {
            if (this.driverPath.get(i).equals(trip)) {
                return true;
            }
        }
        return false;
    }






    @Override
    public String toString() {
        //iDVehicle; nbTrips; idStartDepot; Arraylist of [trip id]; idEndDepot
        String s = idOfDriver +" "+driverPath.size()+" "+this.getIdOfStartDepot();
        for(int i=0;i<driverPath.size();i++){
            s+=" "+ driverPath.get(i).getIdOfTrip()+" "+driverPath.get(i).getDrivingStatus();
        }
       // s+=" "+ this.getIdOfEndingDepot();
        return s;

//        return "PathForDriver{" +
//                " idOfDriver=" + idOfDriver +
//                ", driverPath=" + driverPath +
//                " };"+ "\n"+
//                "\t workingTimeInThisShift: " +this.getTotalWorkingTime()+ " minutes"+
//               ", drivingTimeInThisShift: "+ this.getTotalDrivingTime()+" minutes";
    }


//    public static void main(String[] args) {
//        InstanceReader reader = new InstanceReader("instanceOfRoutingAndScheduling.txt");
//        Instance instance = reader.readFile();
//        //String s=instance.getCrew(0).getEndPoint();
//
//        PathForDriver pathForTheFistCrew = new PathForDriver(instance, 0);
//        pathForTheFistCrew.addTrip(instance.getTrip(6));
//        pathForTheFistCrew.addTrip(instance.getTrip(1));
//        pathForTheFistCrew.addTrip(instance.getTrip(2));
//
//        PathForDriver pathForTheSecondCrew = new PathForDriver(instance, 1);
//        pathForTheSecondCrew.addTrip(instance.getTrip(0));
//        pathForTheSecondCrew.addTrip(instance.getTrip(5));
//        pathForTheSecondCrew.addTrip(instance.getTrip(4));
//        pathForTheSecondCrew.addTrip(instance.getTrip(3));
//
//
//        System.out.println(pathForTheFistCrew);
//        System.out.println(pathForTheSecondCrew);
//
//        boolean feasible = pathForTheFistCrew.isPathFeasible(true);
//        boolean fea = pathForTheSecondCrew.isPathFeasible(true);
//
//        System.out.println("This path for the first crew is feasible? " + feasible);
//        System.out.println("This path for the second crew is feasible? " + fea);
//
//        System.out.println("The cost for crew in the first path is: " + pathForTheFistCrew.getCostOfPath());
//        System.out.println("The cost for crew in the second path is: " + pathForTheSecondCrew.getCostOfPath());
//
////        boolean isPresent = pathForTheFistCrew.isPresentInPathOfCrew(instance.getLeg(3));
////        System.out.println("This leg has shown in this path of crew? " + isPresent);
//    }
}
