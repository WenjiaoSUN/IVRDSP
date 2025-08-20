package Solution;

import Instance.*;
import Solution.RoutesReader;
import Solution.SchedulesReader;
import ilog.concert.IloException;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.LinkedList;

/**
 * the solution file should contain several paths of aircraft and several paths of crew
 * we need use Array or List
 */
public class Solution {
    private Instance instance;
    private Schedules schedules;
    private Routes routes;
    private ArrayList<CombineTripInfor> combineTripInfors; //there are some combine informations


    public Solution(Instance instance, Schedules schedules,Routes routes) {
        this.instance = instance;
        this.schedules = schedules;
        this.routes=routes;
        this.combineTripInfors= new ArrayList<CombineTripInfor>();
    }

    public ArrayList<PathForVehicle> getPathForVehicles() {
        return routes.getPathForVehicles();
    }

    public ArrayList<DriverSchedule> getPathForDrivers() {
        return schedules.getSchedules();
    }

    public void addPathInSetForVehicle(PathForVehicle pathForVehicle) {
        this.routes.addRoute(pathForVehicle);
    }

    public void addPathInSetForDriver(DriverSchedule driverSchedule) {
        this.schedules.addSchedule(driverSchedule);
    }

    public double getTotalChangeoverCostForAllDriver() {
        double changeoverCost = 0;
        for (int d = 0; d < this.schedules.getSchedules().size(); d++) {
//            System.out.println("for the driver path_"+d+"\n");
            DriverSchedule driverSchedule = this.schedules.getSchedules().get(d);
            for (int i = 0; i < driverSchedule.getSchedule().size() - 1; i++) {
                int idOfFormerTrip = driverSchedule.getSchedule().get(i).getIdOfTrip();
                int idOfLatterTrip =  driverSchedule.getSchedule().get(i + 1).getIdOfTrip();
                boolean workingStatusInFormerTrip =  driverSchedule.getSchedule().get(i).getWhetherDriving();
                boolean workingStatusInLatterTrip = driverSchedule.getSchedule().get(i + 1).getWhetherDriving();
                int idOfVehicleInFormerTrip = this.routes.getIdVehicleFirstPresentTrip(instance.getTrip(idOfFormerTrip));
                int idOfVehicleInLatterTrip = this.routes.getIdVehicleFirstPresentTrip(instance.getTrip(idOfLatterTrip));

                if ((workingStatusInFormerTrip != workingStatusInLatterTrip) || (idOfVehicleInFormerTrip != idOfVehicleInLatterTrip)) {
                    changeoverCost = changeoverCost + this.instance.getCostForChangeOver(idOfFormerTrip, idOfLatterTrip);
                    changeoverCost = Math.round(100.0 * changeoverCost) / 100.0;
                    //System.out.println("Until now total changOver Cost is " + changeoverCost+ " because of "+"idOfDriver_"+d+" formerTrip_"+idOfFormerTrip+" latterTrip_"+idOfLatterTrip);
                }
                if ((workingStatusInFormerTrip == false && workingStatusInLatterTrip == false) && (idOfVehicleInFormerTrip != idOfVehicleInLatterTrip)) {//when both trip is passenger,but it change vehicle, then we dont need to calculate the changeover cost
                    changeoverCost = changeoverCost - this.instance.getCostForChangeOver(idOfFormerTrip, idOfLatterTrip);
                    changeoverCost = Math.round(100.0 * changeoverCost) / 100.0;
                }

            }
        }
        // this is due to the driver changing status, so in driver schedule part it already be calculated?????????why????????????
        double totalChangeStatusCostInDriverScheduleSolution = 0;
        System.out.println("changeover cost in driver schedule is " + totalChangeStatusCostInDriverScheduleSolution);
        return changeoverCost - totalChangeStatusCostInDriverScheduleSolution;
    }

    public double getFixedCostForAllVehiclesInPlanning() {
        return this.routes.getPathForVehicles().size() * instance.getFixedCostForVehicle();
    }

    public double getFixedCostForAllDriversInPlanning() {
        return this.schedules.getSchedules().size() * instance.getFixedCostForDriver();
    }

    public double getTotalFixedCost() {
        return this.getFixedCostForAllVehiclesInPlanning() + this.getFixedCostForAllDriversInPlanning();
    }

    public double getIdleTimeCostOfAllVehiclesInPlanning() {
        double cost = 0;
        for (int i = 0; i < this.routes.getRoutes().size(); i++)
            cost = cost + this.routes.getRoutes().get(i).getIdleTimeCostOfVehiclePath();
        return cost;
    }


    public double getIdleTimeCostOfAllDriversInPlanning() {
        double cost = 0;
        for (int i = 0; i < this.schedules.getSchedules().size(); i++)
            cost = cost + this.schedules.getSchedules().get(i).getIdleTimeCostOfDriverPath();
        return cost;
    }

    public double getTotalIdleTimeCost() {

        return this.getIdleTimeCostOfAllVehiclesInPlanning() + this.getIdleTimeCostOfAllDriversInPlanning();
    }

    public double getTotalCost() {
        return this.getTotalFixedCost() + this.getTotalIdleTimeCost() + this.getTotalChangeoverCostForAllDriver();
    }

    public int getNbDriverInSolution() {
        return this.schedules.getSchedules().size();
    }

    public int getNbVehicleInSolution() {
        return this.routes.getRoutes().size();
    }

    public ArrayList<CombineTripInfor> getCombineTripInfors() {
        ArrayList<CombineTripInfor> combineTripInforArrayList= new ArrayList<CombineTripInfor>();
        for(int i=0;i<instance.getNbTrips();i++){
            Trip trip=instance.getTrip(i);
            if(trip.getNbVehicleNeed()>1.99){
                int idTrip=trip.getIdOfTrip();
                int idLeadingVehicle=this.routes.getIdVehicleFirstPresentTrip(trip);
                int idDrivingDriver=this.schedules.getIdDriverFirstDriving(trip);
                CombineTripInfor combineTripInfor = new CombineTripInfor(idTrip,idDrivingDriver,idLeadingVehicle);
                combineTripInforArrayList.add(combineTripInfor);
            }
        }
        return combineTripInforArrayList;
    }
    /**
     * This is the second part, which is help two check whether the solution is feasible it can be decomposed to  1,2,3,4 steps
     * 1 check whether all paths are feasible--which means the path is connected well; it can just call the methods  "isPathForAircraftFeasible" and "isPathForCrewFeasible"
     * in class PathForVehicle and class PathForDriver
     * 2 check every node is visited by one crew and aircraft; we can examine all the legs whether they have been found  at least once in the path of aircraft and once in the path of the crew,
     * it can call the methods "isPresentInPathOfAircraft"&"isPresentInPathOfCrew"  in class PathForVehicle and class PathForDriver
     * 3 in the one specific solution, for one crew and one aircraft there is no possible to have more than one path_(avoid the situation which more than one paths for a specific aircraft or  a specific crew)
     * think adverse,it turns out to count how many the id of aircraft (or id of the crew) shows up throughout all the Routes
     * 4.check when the connection time is less than 1h, whether the path and crew not change like the former leg
     */


    /**
     * This is the last part, which is about the printInfile,in order to give the solution into a file
     */

    public void printInfile(String fileName) {
        PrintWriter writer;
        try {
            writer = new PrintWriter(fileName);
            writer.println("// The mini cost:" + this.getTotalCost() + " The fixed cost for vehicle and driver :" + this.getTotalFixedCost());

            writer.println("//The idle cost for vehicle and driver :" + this.getTotalIdleTimeCost());
            writer.println("// The changeover cost for all drivers:" + this.getTotalChangeoverCostForAllDriver());

            for (PathForVehicle pathForVehicle : this.routes.getRoutes()) {
                writer.println(pathForVehicle);
            }

            for (DriverSchedule driverSchedule: this.schedules.getSchedules()) {
                writer.println(driverSchedule);
            }

            writer.close();
        } catch (FileNotFoundException e) {
            e.printStackTrace();
        }

    }

    public int getNbTripsWithPassenger() {
        int nbTripsWithPassengerInTotal = 0;
        for (int s = 0; s < this.schedules.getSchedules().size(); s++) {
            DriverSchedule driverSchedule = this.schedules.getSchedules().get(s);
            for (int t = 0; t < driverSchedule.getSchedule().size(); t++) {
                TripWithWorkingStatus tripWithWorkingStatus = driverSchedule.getSchedule().get(t);
                Boolean whetherDrive = tripWithWorkingStatus.getWhetherDriving();
                if (whetherDrive == false) {
                    nbTripsWithPassengerInTotal = nbTripsWithPassengerInTotal + 1;
                }
            }

        }
        return nbTripsWithPassengerInTotal;
    }


    public int getNbTripsWithPassenger_Normal() {
        int nbTripsWithPassengerForNormalTrip = 0;

        for (int s = 0; s < this.schedules.getSchedules().size(); s++) {
           DriverSchedule driverSchedule =this.schedules.getSchedules().get(s);
            for (int t = 0; t <driverSchedule.getSchedule().size(); t++) {
               TripWithWorkingStatus tripWithDriveInfos = driverSchedule.getSchedule().get(t);
                Boolean whetherDrive = tripWithDriveInfos.getWhetherDriving();

                int nbVehicleNeedInThisTrip = tripWithDriveInfos.getNbVehicleNeed();

                if (nbVehicleNeedInThisTrip == 1 && whetherDrive == false) {
                    nbTripsWithPassengerForNormalTrip = nbTripsWithPassengerForNormalTrip + 1;
                }

            }

        }
        return nbTripsWithPassengerForNormalTrip;
    }

    public int getNbTripsWithPassenger_Combine() {
        int nbTripsWithPassengerForCombineTrip = 0;

        for (int s = 0; s < this.schedules.getSchedules().size(); s++) {
            DriverSchedule driverSchedule=this.schedules.getSchedules().get(s);
            for (int t = 0; t < driverSchedule.getSchedule().size(); t++) {
                TripWithWorkingStatus tripWithDriveInfos = driverSchedule.getSchedule().get(t);
                Boolean whetherDrive = tripWithDriveInfos.getWhetherDriving();

                int nbVehicleNeedInThisTrip = tripWithDriveInfos.getNbVehicleNeed();

                if (nbVehicleNeedInThisTrip > 1 && whetherDrive == false) {
                    nbTripsWithPassengerForCombineTrip = nbTripsWithPassengerForCombineTrip + 1;
                }

            }

        }
        return nbTripsWithPassengerForCombineTrip;
    }

    public double getNbTripsPerDriver() {
        int nbTotalTrips = 0;
        double nbTripsPerDriver = 0;
        int nbDrivers = this.schedules.getSchedules().size();
        for (int s = 0; s <this.schedules.getSchedules().size(); s++) {
            DriverSchedule driverSchedule = this.schedules.getSchedules().get(s);
            int nbTripsForDriverS = driverSchedule.getSchedule().size();
            nbTotalTrips = nbTotalTrips + nbTripsForDriverS;
        }
        nbTripsPerDriver = (double) (nbTotalTrips / nbDrivers);
        return nbTripsPerDriver;
    }

    public double getWorkingTimePerDriver() {
        double totalWorkingTime = 0;
        double workingTimePerDriver = 0;
        int nbDrivers = this.schedules.getSchedules().size();
        for (int s = 0; s <  this.schedules.getSchedules().size(); s++) {
            DriverSchedule driverSchedule = this.schedules.getSchedules().get(s);
            int nbTripsForDriverS = driverSchedule.getSchedule().size();
            double startWorkTimeS = driverSchedule.getSchedule().get(0).getDepartureTime();
            double endWorkTimeS = driverSchedule.getSchedule().get(nbTripsForDriverS - 1).getArrivalTime();
            double workingTimeS = endWorkTimeS - startWorkTimeS;
            totalWorkingTime = totalWorkingTime + workingTimeS;
        }
        workingTimePerDriver = (double) (totalWorkingTime / nbDrivers);
        return workingTimePerDriver;
    }

    public double getDrivingTimePerDriver() {
        double totalDriverTime = 0;
        double drivingTimePerDriver = 0;
        int nbDrivers = this.schedules.getSchedules().size();
        for (int s = 0; s < this.schedules.getSchedules().size(); s++) {
            DriverSchedule driverSchedule = this.schedules.getSchedules().get(s);
            for (int t = 0; t <driverSchedule.getSchedule().size(); t++) {
                TripWithWorkingStatus tripWithWorkingStatus =driverSchedule.getSchedule().get(t);
                Boolean whetherDrive = tripWithWorkingStatus.getWhetherDriving();

                if (whetherDrive == true) {
                    double driveTimeTForS = tripWithWorkingStatus.getArrivalTime() - tripWithWorkingStatus.getDepartureTime();
                    totalDriverTime = totalDriverTime + driveTimeTForS;
                }

            }
        }
        drivingTimePerDriver =(double)  (totalDriverTime / nbDrivers);
        return drivingTimePerDriver;
    }

    public double getPassengerTimePerDriver() {
        double totalPassengerTime = 0;
        double passengerTimePerDriver = 0;
        int nbDrivers = this.schedules.getSchedules().size();
        for (int s = 0; s < this.schedules.getSchedules().size(); s++) {
            DriverSchedule driverSchedule = this.schedules.getSchedules().get(s);
            for (int t = 0; t < driverSchedule.getSchedule().size(); t++) {
                TripWithWorkingStatus tripWithWorkingStatus = driverSchedule.getSchedule().get(t);
                Boolean whetherDrive = tripWithWorkingStatus.getWhetherDriving();

                if (whetherDrive == false) {
                    double passengerTimeTForS =tripWithWorkingStatus.getArrivalTime() - tripWithWorkingStatus.getDepartureTime();
                    totalPassengerTime = totalPassengerTime + passengerTimeTForS;
                }

            }
        }
        passengerTimePerDriver = (double) (totalPassengerTime / nbDrivers);
        return passengerTimePerDriver;
    }


    public double getIdleTimePerDriver() {
        double totalIdleTime = 0;
        double idleTimePerDriver = 0;
        int nbDrivers = this.schedules.getSchedules().size();
        for (int s = 0; s < this.schedules.getSchedules().size(); s++) {
           DriverSchedule driverSchedule = this.schedules.getSchedules().get(s);
            for (int t = 0; t < driverSchedule.getSchedule().size() - 1; t++) {
                TripWithWorkingStatus tripWithDriveInfos_F = driverSchedule.getSchedule().get(t);
                int j = t + 1;
                    TripWithWorkingStatus tripWithDriveInfos_S = driverSchedule.getSchedule().get(j);
                    double previousTripEndTime = tripWithDriveInfos_F.getArrivalTime();
                    double latterTripStartTime = tripWithDriveInfos_S.getDepartureTime();
                    double idleTime = latterTripStartTime - previousTripEndTime;
                    totalIdleTime = totalIdleTime + idleTime;

            }
        }
        idleTimePerDriver =(double) (totalIdleTime / nbDrivers) ;
        return idleTimePerDriver;
    }


    public double getNbChangeOvers() {
        int nbTotalChangeOver = 0;
        double nbChangeOverPerDriver = 0;
        int nbDrivers = this.schedules.getSchedules().size();
        //System.out.println("nb Drivers=" + nbDrivers);
        for (int s = 0; s < this.schedules.getSchedules().size(); s++) {
            DriverSchedule driverSchedule = this.schedules.getSchedules().get(s);
            for (int t = 0; t < driverSchedule.getSchedule().size() - 1; t++) {
                TripWithWorkingStatus tripWithDriveInfos_F = driverSchedule.getSchedule().get(t);
                int j = t + 1;
                TripWithWorkingStatus tripWithDriveInfos_S =driverSchedule.getSchedule().get(j);


                boolean previousTripStatus = tripWithDriveInfos_F.getWhetherDriving();
                int idVehicle_previous = this.routes.getIdVehicleFirstPresentTrip(instance.getTrip(tripWithDriveInfos_F.getIdOfTrip()));

                boolean latterTripStatus = tripWithDriveInfos_S.getWhetherDriving();
                int idVehicle_latter = this.routes.getIdVehicleFirstPresentTrip(instance.getTrip(tripWithDriveInfos_S.getIdOfTrip()));

                if ((idVehicle_latter != idVehicle_previous) || (previousTripStatus != latterTripStatus)) {
                    nbTotalChangeOver = nbTotalChangeOver + 1;
                }
                if ((idVehicle_latter != idVehicle_previous) && previousTripStatus == false && latterTripStatus == false) {
                    nbTotalChangeOver = nbTotalChangeOver - 1;
                }


            }
        }
        //Until now total changOver Cost isSystem.out.println("total nb Changeover " + nbTotalChangeOver);
//        nbChangeOverPerDriver = (double) (nbTotalChangeOver / nbDrivers);
        return nbTotalChangeOver;
    }


    public double getNbChangeOverPerDriver_Status() {
        double nbTotalChangeOver_Status = 0;
        double nbChangeOverPerDriver_Status = 0;
        int nbDrivers = this.schedules.getSchedules().size();
        for (int s = 0; s < this.schedules.getSchedules().size(); s++) {
            DriverSchedule driverSchedule= this.schedules.getSchedules().get(s);
            for (int t = 0; t < driverSchedule.getSchedule().size() - 1; t++) {
                TripWithWorkingStatus tripWithWorkingStatus1 = driverSchedule.getSchedule().get(t);

               TripWithWorkingStatus tripWithWorkingStatus2= driverSchedule.getSchedule().get(t+1);
                boolean previousTripStatus = tripWithWorkingStatus1.getWhetherDriving();
                boolean latterTripStatus = tripWithWorkingStatus2.getWhetherDriving();

                if (previousTripStatus != latterTripStatus) {
                    nbTotalChangeOver_Status = nbTotalChangeOver_Status + 1;
                }

            }
        }

        System.out.println("total nb Changeover by change status=" + nbTotalChangeOver_Status);
        nbChangeOverPerDriver_Status =  nbTotalChangeOver_Status / nbDrivers;
        return nbChangeOverPerDriver_Status;
    }


    public double getNbChangeOverPerDriver_Vehicle() {
        double nbTotalChangeOver_Vehicle = 0;
        double nbChangeOverPerDriver_Vehicle = 0;
        int nbDrivers = this.schedules.getSchedules().size();
        for (int s = 0; s < this.schedules.getSchedules().size(); s++) {
           DriverSchedule driverSchedule = this.schedules.getSchedules().get(s);
            for (int t = 0; t < driverSchedule.getSchedule().size() - 1; t++) {
                TripWithWorkingStatus tripWithDriveInfos_F = driverSchedule.getSchedule().get(t);
                TripWithWorkingStatus tripWithDriveInfos_S = driverSchedule.getSchedule().get(t+1);
                boolean previousTripStatus = tripWithDriveInfos_F.getWhetherDriving();
                int idVehicle_previous = this.routes.getIdVehicleFirstPresentTrip(instance.getTrip(tripWithDriveInfos_F.getIdOfTrip()));

                boolean latterTripStatus = tripWithDriveInfos_S.getWhetherDriving();
                int idVehicle_latter =this.routes.getIdVehicleFirstPresentTrip(instance.getTrip(tripWithDriveInfos_S.getIdOfTrip()));

                if (idVehicle_latter != idVehicle_previous) {
                    nbTotalChangeOver_Vehicle = nbTotalChangeOver_Vehicle + 1;

                }
                if ((idVehicle_latter != idVehicle_previous) && previousTripStatus == false && latterTripStatus == false) {
                    nbTotalChangeOver_Vehicle = nbTotalChangeOver_Vehicle - 1;
                }

            }
        }
        //System.out.println("total nb Changeover by change vehicle=" + nbTotalChangeOver_Vehicle);
        nbChangeOverPerDriver_Vehicle = nbTotalChangeOver_Vehicle / nbDrivers;
        return nbChangeOverPerDriver_Vehicle;
    }


    @Override
    public String toString() {
        String s = "Solution{" + ", pathForVehicles=";//idVehicle, nbTrips, idStDepot, [idTrips], idEnDepot
        for (int r = 0; r < this.routes.getRoutes().size(); r++) {
            s += "\n " + this.routes.getRoutes().get(r);
        }
        s+=",driverSchedules";
        for(int d=0;d<this.schedules.getSchedules().size();d++){
            s+= "\n" +this.schedules.getSchedules().get(d);
        }

        return s;
    }

    public static void main(String[] args) throws IOException, IloException {
        InstanceReader instanceReader = new InstanceReader("inst_nbCity05_Size180_Day1_nbTrips300_combPer0.25.txt");
        Instance instance= instanceReader.readFile();
        System.out.println(instance);
        SchedulesReader schedulesReader = new SchedulesReader("scheduleSolution_inst_nbCity05_Size180_Day1_nbTrips300_combPer0.25.txt",instance);
        Schedules schedules = schedulesReader.readFile();
        System.out.println(schedules);
        RoutesReader routesReader= new RoutesReader("routeSolution_inst_nbCity05_Size180_Day1_nbTrips300_combPer0.25.txt",instance);
        Routes routes=routesReader.readFile();
        System.out.println(routes);

        Solution solution = new Solution(instance,schedules,routes);
        System.out.println(solution);



    }
}
