package SolutionOfInstance;

import Instance.Instance;
import Instance.InstanceReader;
import Instance.Trip;
import Instance.Depot;

import java.io.IOException;
import java.util.ArrayList;

public class Solution {
    private String nameOfSolution;
    private Instance instance;
    private int nbVehicles;
    private int nbDrivers;
    private double totalCostInSolutionFile;

    public ArrayList<VehicleRoute> vehicleRoutes;
    public ArrayList<DriverSchedule> driverSchedules;
    public ArrayList<CombinedInformation> combinedInformationArrayList;

    public Solution(String nameOfSolution, Instance instance, int nbVehicles, int nbDrivers, double totalCostInSolutionFile) {
        this.nameOfSolution = nameOfSolution;
        this.instance = instance;
        this.nbVehicles = nbVehicles;
        this.nbDrivers = nbDrivers;
        this.totalCostInSolutionFile = totalCostInSolutionFile;
        this.vehicleRoutes = new ArrayList<>();
        this.driverSchedules = new ArrayList<>();
        this.combinedInformationArrayList = new ArrayList<>();
    }

    public ArrayList<VehicleRoute> getVehicleRoutes() {
        return vehicleRoutes;
    }

    public ArrayList<DriverSchedule> getDriverSchedules() {
        return driverSchedules;
    }

    public ArrayList<CombinedInformation> getCombinedInformationArrayList() {
        return combinedInformationArrayList;
    }

    public double getTotalCostInSolutionFile() {
        return this.totalCostInSolutionFile;
    }


    // each trip is visited by at least one driver
    public boolean isTripVisitedByAtLeastOneDriver(Trip trip) {
        boolean isTripVisitedByAtLeastOneDriver = false;
        for (int s = 0; s < driverSchedules.size(); s++) {
            DriverSchedule driverSchedule = this.driverSchedules.get(s);
            boolean isVisitedInASchedule = driverSchedule.isTripPresent(trip);
            if (isVisitedInASchedule == true) {
                isTripVisitedByAtLeastOneDriver = true;
                break;
            }
        }
        return isTripVisitedByAtLeastOneDriver;
    }

    //each trip is visited by a given number of vehicle?
    public int nbVehiclesVisitedTrip(Trip trip) {
        int nbVehicleVisitedTrip = 0;
        for (int r = 0; r < this.vehicleRoutes.size(); r++) {
            VehicleRoute vehicleRoute = this.vehicleRoutes.get(r);
            if (vehicleRoute.isTripPresent(trip)) {
                nbVehicleVisitedTrip++;
            }
        }
        return nbVehicleVisitedTrip;
    }

    public boolean isTripVisitedByGivenNbVehicles(Trip trip) {
        boolean isTripVisitedByGivenNbVehicles = false;
        int nbVehicleVisitedTrip = this.nbVehiclesVisitedTrip(trip);
        if (trip.getNbVehicleNeed() == nbVehicleVisitedTrip) {
            isTripVisitedByGivenNbVehicles = true;
        }
        return isTripVisitedByGivenNbVehicles;
    }


    public boolean isDepotHaveSameNbVehicleAsOriginal(Depot depot) {
        boolean isDepotHaveSameNbVehicleAsOriginal = false;
        int nbVehicleStartAtDepot = 0;
        int nbVehicleEndAtDepot = 0;
        for (int v = 0; v < nbVehicles; v++) {
            if (vehicleRoutes.get(v).whetherStartFromThisDepot(depot)) {
                nbVehicleStartAtDepot = nbVehicleStartAtDepot + 1;
            }
            if (vehicleRoutes.get(v).whetherEndAtThisDepot(depot)) {
                nbVehicleEndAtDepot = nbVehicleEndAtDepot + 1;
            }
        }
        if (nbVehicleStartAtDepot == nbVehicleEndAtDepot) {
            isDepotHaveSameNbVehicleAsOriginal = true;
        }
        return isDepotHaveSameNbVehicleAsOriginal;
    }

    public boolean whetherCombinedTripPresentInLeadingVehicleRoute(Trip trip, int idVehicle) {
        boolean whetherCombinedTripPresentInLeadingVehicleRoute = false;
        whetherCombinedTripPresentInLeadingVehicleRoute = this.vehicleRoutes.get(idVehicle).isTripPresent(trip);
        return whetherCombinedTripPresentInLeadingVehicleRoute;
    }

    public boolean whetherCombinedTripPresentInDrivingDriverSchedule(Trip trip, int idDriver) {
        boolean whetherCombinedTripPresentInDrivingDriverSchedule = false;
        whetherCombinedTripPresentInDrivingDriverSchedule = this.driverSchedules.get(idDriver).isTripPresent(trip);
        return whetherCombinedTripPresentInDrivingDriverSchedule;
    }

    public boolean isFeasible(boolean verbose) {
        boolean isFeasible = true;
        //1&2 check each trip is visited by at least one driver and given number of vehicles
        for (int t = 0; t < instance.getNbTrips(); t++) {
            Trip trip = instance.getTrip(t);
            if (this.isTripVisitedByAtLeastOneDriver(trip) == false) {
                isFeasible = false;
                if (verbose) {
                    System.out.println("Infeasible reason: trip_" + trip.getIdOfTrip() + " is not be visited by driver");
                }
                break;
            }
            if (this.isTripVisitedByGivenNbVehicles(trip) == false) {
                isFeasible = false;
                if (verbose) {
                    System.out.println("Infeasible reason: trip_" + trip.getIdOfTrip() + " is not be visited by enough number of vehicles: " + trip.getNbVehicleNeed());
                }
                break;
            }
        }
        //3 &4 check each pair of successive trip in vehicle trip connection time is greater than minPlan time and less than maxPlan time
        for (int r = 0; r < nbVehicles; r++) {
            VehicleRoute vehicleRoute = vehicleRoutes.get(r);
            for (int t = 0; t < vehicleRoute.getNbTrips() - 1; t++) {
                Trip trip1 = vehicleRoute.getTrips().get(t);
                Trip trip2 = vehicleRoute.getTrips().get(t + 1);
                double conTime = trip2.getDepartureTime() - trip1.getArrivalTime();
                if (conTime < instance.getMinPlanTurnTime()) {
                    isFeasible = false;
                    if (verbose) {
                        System.out.println("Infeasible reason: The connection time in vehicle route between trip_" + trip1.getIdOfTrip() + " and trip_" + trip2.getIdOfTrip()
                                + " is less than the minPlanTime:" + instance.getMinPlanTurnTime());
                    }
                    break;
                }
                if (conTime > instance.getMaxPlanTime()) {
                    isFeasible = false;
                    if (verbose) {
                        System.out.println("Infeasible reason: The connection time in vehicle route between trip_" + trip1.getIdOfTrip() + " and trip_" + trip2.getIdOfTrip()
                                + " is greater than the maxPlanTime:" + instance.getMaxPlanTime());
                    }
                    break;
                }

            }
        }
        //5 &6 check each pair of successive trip in driver schedule connection time is greater than minPlan time and less than max Plan time
        for (int s = 0; s < nbDrivers; s++) {
            DriverSchedule driverSchedule = driverSchedules.get(s);
            for (int t = 0; t < driverSchedule.getNbTrips() - 1; t++) {
                Trip trip1 = driverSchedule.getTripWithWorkingStatuses().get(t);
                Trip trip2 = driverSchedule.getTripWithWorkingStatuses().get(t + 1);
                double conTime = trip2.getDepartureTime() - trip1.getArrivalTime();
                if (conTime < instance.getMinPlanTurnTime()) {
                    isFeasible = false;
                    if (verbose) {
                        System.out.println(" Infeasible reason: The connection time in driver schedule between trip_" + trip1.getIdOfTrip() + " and trip_" + trip2.getIdOfTrip()
                                + " is less than the minPlanTime:" + instance.getMinPlanTurnTime());
                    }
                    break;
                }
                if (conTime > instance.getMaxPlanTime()) {
                    isFeasible = false;
                    if (verbose) {
                        System.out.println("Infeasible reason: The connection time  in driver schedule between trip_" + trip1.getIdOfTrip() + " and trip_" + trip2.getIdOfTrip()
                                + " is greater than the maxPlanTime:" + instance.getMaxPlanTime());
                    }
                    break;
                }

            }
        }
        // 7&8 &9 check each Driver schedule maxWorking time and max Driving time is satisfied and  come back to the original depot?
        for (int s = 0; s < nbDrivers; s++) {
            DriverSchedule driverSchedule = this.driverSchedules.get(s);
            if (driverSchedule.isWorkingTimeSatisfied() == false) {
                isFeasible = false;
                if (verbose) {
                    System.out.println("Infeasible reason: The driver_" + s + " total working time is not be satisfied");
                }
                break;
            }
            if (driverSchedule.isDrivingTimeSatisfied() == false) {
                isFeasible = false;
                if (verbose) {
                    System.out.println("Infeasible reason: The driver_" + s + " total driving time is not be satisfied");
                }
                break;
            }
            if (driverSchedule.isArrivedOriginalDepot() == false) {
                isFeasible = false;
                if (verbose) {
                    System.out.println("Infeasible reason: The driver_" + s + " not go back to the original depot_" + driverSchedule.getIdStartDepot()
                            + "with the last trip _" + driverSchedule.getTripWithWorkingStatuses().get(driverSchedule.getTripWithWorkingStatuses().size() - 1)
                            + "idEndCity_" + driverSchedule.getTripWithWorkingStatuses().get(driverSchedule.getTripWithWorkingStatuses().size() - 1).getIdOfEndCity());
                }
                break;
            }
        }
        // 10 each depot have the same nb vehicles as original
        for (int p = 0; p < instance.getNbDepots(); p++) {
            Depot depot = instance.getDepot(p);
            if (this.isDepotHaveSameNbVehicleAsOriginal(depot) == false) {
                isFeasible = false;
                if (verbose) {
                    System.out.println("Infeasible reason: The depot" + depot.getIdOfDepot() + " has not same nbVehicles as before");
                }
                break;
            }

        }
        //11 & 12 check each combined trip exists in leading vehicle trip and driving driver schedule?
        for (int c = 0; c < instance.getNbCombinedTrips(); c++) {
            CombinedInformation combinedInformation = this.combinedInformationArrayList.get(c);
            Trip trip = combinedInformation.getCombinedTrip();
            int idDrivingDriver = combinedInformation.getIdDrivingDriver();
            int idLeadingVehicle = combinedInformation.getIdLeadingVehicle();
            if (this.whetherCombinedTripPresentInDrivingDriverSchedule(trip, idDrivingDriver) == false) {
                isFeasible = false;
                if (verbose) {
                    System.out.println("Infeasible reason: The combined trip" + trip + " has not present in the driving driver schedule_" + idDrivingDriver);
                }
                break;

            }
            if (this.whetherCombinedTripPresentInLeadingVehicleRoute(trip, idLeadingVehicle) == false) {
                isFeasible = false;
                if (verbose) {
                    System.out.println("Infeasible reason: The combined trip_" + trip + " has not present in the leading vehicle_" + idLeadingVehicle);
                }
                break;
            }
        }
        return isFeasible;
    }


    public double calculateTotalCostForDrivers() {
        double totalCostForDrivers = 0;
        for (int s = 0; s < this.driverSchedules.size(); s++) {
            DriverSchedule driverSchedule = this.driverSchedules.get(s);
            double costOfGivenSchedule = 0;
            double totalIdleTimeCostInGivenSchedule = 0;
            double totalChangeOverCostInGivenSchedule = 0;
            for (int t = 0; t < driverSchedule.getNbTrips() - 1; t++) {
                //formerTripInformation
                TripWithWorkingStatus tripWithWorkingStatus_former = driverSchedule.getTripWithWorkingStatuses().get(t);
                int idTripInDriverSchedule_former = tripWithWorkingStatus_former.getIdOfTrip();
                Trip tripInDriverSchedule_former = instance.getCorrespondingIdTrip(idTripInDriverSchedule_former);
                boolean whetherDrive_former = tripWithWorkingStatus_former.isWhetherDriving();
                int idVehiclePerformDriverSchedule_former = Integer.MAX_VALUE;

                //latterTripInformation
                TripWithWorkingStatus tripWithWorkingStatus_latter = driverSchedule.getTripWithWorkingStatuses().get(t + 1);
                int idTripInDriverSchedule_latter = tripWithWorkingStatus_latter.getIdOfTrip();
                Trip tripInDriverSchedule_latter = instance.getCorrespondingIdTrip(idTripInDriverSchedule_latter);
                boolean whetherDriver_latter = tripWithWorkingStatus_latter.isWhetherDriving();
                int idVehiclePerformDriverSchedule_latter = Integer.MAX_VALUE;

                for (int r = 0; r < vehicleRoutes.size(); r++) {
                    VehicleRoute vehicleRoute = this.vehicleRoutes.get(r);
                    boolean isTripInVehicleRoute_former = vehicleRoute.isTripPresent(tripInDriverSchedule_former);
                    boolean isTripInVehicleRoute_latter = vehicleRoute.isTripPresent(tripInDriverSchedule_latter);

                    //Case1: normal trip to normal trip

                    if (tripInDriverSchedule_former.getNbVehicleNeed() == 1 && tripInDriverSchedule_latter.getNbVehicleNeed() == 1) {
                        if (isTripInVehicleRoute_former) {
                            idVehiclePerformDriverSchedule_former = r;
                        }
                        if (isTripInVehicleRoute_latter) {
                            idVehiclePerformDriverSchedule_latter = r;
                        }
                    }
                    //Case2: combine trip to normal trip
                    else if (tripInDriverSchedule_former.getNbVehicleNeed() > 1 && tripInDriverSchedule_latter.getNbVehicleNeed() == 1) {
                        //check the combine list the idvehicle in combined trip should be the leading vehicle (combine trip should be the current trip we care)
                        for (int c = 0; c < this.combinedInformationArrayList.size(); c++) {
                            CombinedInformation combinedInformation = this.combinedInformationArrayList.get(c);
                            Trip combineTrip = combinedInformation.getCombinedTrip();
                            int idCombineTrip = combineTrip.getIdOfTrip();
                            int idLeadingVehicle = combinedInformation.getIdLeadingVehicle();
                            if (idCombineTrip == idTripInDriverSchedule_former) {
                                idVehiclePerformDriverSchedule_former = idLeadingVehicle;
                            }
                        }
                        if (isTripInVehicleRoute_latter) {
                            idVehiclePerformDriverSchedule_latter = r;
                        }

                    }
                    // Case3: normal trip to combine trip
                    else if (tripInDriverSchedule_former.getNbVehicleNeed() == 1 && tripInDriverSchedule_latter.getNbVehicleNeed() > 1) {
                        //check the combine list the idvehicle in combined trip should be the leading vehicle (combine trip should be the current trip we care)
                        for (int c = 0; c < this.combinedInformationArrayList.size(); c++) {
                            CombinedInformation combinedInformation = this.combinedInformationArrayList.get(c);
                            Trip combineTrip = combinedInformation.getCombinedTrip();
                            int idCombineTrip = combineTrip.getIdOfTrip();
                            int idLeadingVehicle = combinedInformation.getIdLeadingVehicle();
                            if (idCombineTrip == idTripInDriverSchedule_latter) {
                                idVehiclePerformDriverSchedule_former = idLeadingVehicle;
                            }
                        }
                        if (isTripInVehicleRoute_former) {
                            idVehiclePerformDriverSchedule_latter = r;
                        }

                    }
                    // Case4: combine trip to combine trip
                    else if (tripInDriverSchedule_former.getNbVehicleNeed() > 1 && tripInDriverSchedule_latter.getNbVehicleNeed() > 1) {
                        for (int c = 0; c < this.combinedInformationArrayList.size(); c++) {
                            CombinedInformation combinedInformation = this.combinedInformationArrayList.get(c);
                            Trip combineTrip = combinedInformation.getCombinedTrip();
                            int idCombineTrip = combineTrip.getIdOfTrip();
                            int idLeadingVehicle = combinedInformation.getIdLeadingVehicle();
                            if (idCombineTrip == idTripInDriverSchedule_former) {
                                idVehiclePerformDriverSchedule_former = idLeadingVehicle;
                            }
                            if (idCombineTrip == idTripInDriverSchedule_latter) {
                                idVehiclePerformDriverSchedule_latter = idLeadingVehicle;
                            }
                        }
                    }
                }

                totalIdleTimeCostInGivenSchedule = totalIdleTimeCostInGivenSchedule + instance.getIdleTimeCostForDriver(idTripInDriverSchedule_former, idTripInDriverSchedule_latter);

                if (whetherDriver_latter != whetherDrive_former || idVehiclePerformDriverSchedule_latter != idVehiclePerformDriverSchedule_former) {
                    totalChangeOverCostInGivenSchedule = totalChangeOverCostInGivenSchedule + instance.getCostForChangeOver(idTripInDriverSchedule_former, idTripInDriverSchedule_latter);
                }
                if (whetherDriver_latter == false && whetherDrive_former == false && idVehiclePerformDriverSchedule_latter != idVehiclePerformDriverSchedule_former) {
                    totalChangeOverCostInGivenSchedule = totalChangeOverCostInGivenSchedule - instance.getCostForChangeOver(idTripInDriverSchedule_former, idTripInDriverSchedule_latter);
                }

                boolean areSuccesiveInVehiclePath=false;
                for(int r=0;r<vehicleRoutes.size();r++){
                    VehicleRoute pathForVehicle= this.vehicleRoutes.get(r);
                    if(idVehiclePerformDriverSchedule_former==idVehiclePerformDriverSchedule_latter) {
                        if (pathForVehicle.getIdVehicle() ==idVehiclePerformDriverSchedule_former){
                            areSuccesiveInVehiclePath=pathForVehicle.whetherTwoTripSuccessive_InVehicleRoute( idTripInDriverSchedule_former,idTripInDriverSchedule_latter);
                        }
                    }
                }
                if((whetherDrive_former == whetherDriver_latter )
                        &&(idVehiclePerformDriverSchedule_former == idVehiclePerformDriverSchedule_latter)
                        &&(areSuccesiveInVehiclePath==false)){
                    totalChangeOverCostInGivenSchedule =totalChangeOverCostInGivenSchedule +this.instance.getCostForChangeOver(idTripInDriverSchedule_former, idTripInDriverSchedule_latter);

                }


            }
            costOfGivenSchedule = totalIdleTimeCostInGivenSchedule + totalChangeOverCostInGivenSchedule + instance.getFixedCostForDriver();
            totalCostForDrivers = totalCostForDrivers + costOfGivenSchedule;
        }

        return totalCostForDrivers;
    }


    public double calculateTotalCostForVehicles() {
        double totalCostForVehicles = 0;
        for (int r = 0; r < this.vehicleRoutes.size(); r++) {
            VehicleRoute vehicleRoute = this.vehicleRoutes.get(r);
            double givenVehicleRouteCost = 0;
            double totalIdleTimeCost = 0;
            for (int t = 0; t < vehicleRoute.getNbTrips() - 1; t++) {
                //formerTripInformation
                Trip tripInVehicleRoute_former = vehicleRoute.getTrips().get(t);
                //latterTripInformation
                Trip tripInVehicleRoute_latter = vehicleRoute.getTrips().get(t + 1);
                totalIdleTimeCost = totalIdleTimeCost + instance.getIdleTimeCostForVehicle(tripInVehicleRoute_former.getIdOfTrip(), tripInVehicleRoute_latter.getIdOfTrip());
            }
            givenVehicleRouteCost = totalIdleTimeCost + instance.getFixedCostForVehicle();
            totalCostForVehicles = totalCostForVehicles + givenVehicleRouteCost;
        }
        return totalCostForVehicles;

    }

    public double getTotalCostOfSolutionByCalculation() {
        return this.calculateTotalCostForDrivers() + this.calculateTotalCostForVehicles();
    }


    public boolean isTotalCostSameAsFile() {
        return (this.totalCostInSolutionFile == this.getTotalCostOfSolutionByCalculation());
    }

    public String getNameOfSolution() {
        return nameOfSolution;
    }

    public Instance getInstance() {
        return instance;
    }

    public int getNbVehicles() {
        return nbVehicles;
    }

    public int getNbDrivers() {
        return nbDrivers;
    }

    public boolean whetherSameSolution(Solution solution) {
        boolean isSameSolution = true;
        if (!this.getInstance().equals(solution.getInstance())) {
            isSameSolution = false;
            System.out.println("Two solutions are from different instances.");
        } else {
            if (this.getNbVehicles() != solution.getNbVehicles()) {
                isSameSolution = false;
                System.out.println("Two solutions have different number of vehicles.");
            } else {
                if (this.getNbDrivers() != solution.getNbDrivers()) {
                    isSameSolution = false;
                    System.out.println("Two solutions have different number of drivers.");
                } else {
                    if (this.getTotalCostInSolutionFile() != solution.getTotalCostInSolutionFile()) {
                        isSameSolution = false;
                        System.out.println("Two solution have different total cost");
                    } else {//check the vehicle routes list
                        boolean whetherAllVehicleRoutesAreSame = true;
                        int nbFindSameRoute = 0;
                        for (int r = 0; r < this.getVehicleRoutes().size(); r++) {
                            VehicleRoute vehicleRoute_r = this.vehicleRoutes.get(r);
                            boolean whetherHaveRouteExactlyAsSameVehicleRoute_r = false;
                            for (int rr = 0; rr < solution.getVehicleRoutes().size(); rr++) {
                                VehicleRoute vehicleRoute_rr = solution.vehicleRoutes.get(rr);
                                if (vehicleRoute_r.whetherVehicleRouteIsSame(vehicleRoute_rr)) {
                                    whetherHaveRouteExactlyAsSameVehicleRoute_r = true;
                                    break;
                                }
                            }
                            System.out.println("whether have the exactly vehicle route_" + r + " " + whetherHaveRouteExactlyAsSameVehicleRoute_r + " " + vehicleRoute_r);
                            if (whetherHaveRouteExactlyAsSameVehicleRoute_r == false) {
                                // No any vehicle route is the same as the current vehicle rout without consider the order
                                // as long as one is false
                                whetherAllVehicleRoutesAreSame = false;
                                isSameSolution = false;
                                System.out.println("the current two solutions are different, as there is no vehicle route_" + r + " in the parameter solution");
                                break;
                            } else {
                                nbFindSameRoute++;
                            }
                        }
                        if (whetherAllVehicleRoutesAreSame) {// now check the all the driver schedules
                            System.out.println("now check the driver schedules ");
                            boolean whetherAllDriverScheduleAreSame = true;
                            for (int s = 0; s < this.getDriverSchedules().size(); s++) {
                                DriverSchedule driverSchedule_s = this.getDriverSchedules().get(s);
                                boolean whetherHaveDriverScheduleExactlyAsSameDriverSchedule_s = false;
                                for (int ss = 0; ss < solution.getDriverSchedules().size(); ss++) {
                                    DriverSchedule driverSchedule_ss = solution.driverSchedules.get(ss);
                                    if (driverSchedule_s.whetherDriverScheduleIsSame(driverSchedule_ss)) {
                                        whetherHaveDriverScheduleExactlyAsSameDriverSchedule_s = true;
                                        System.out.println("Check whether have the driver as same as " + s + " " + whetherHaveDriverScheduleExactlyAsSameDriverSchedule_s);
                                        break;
                                    }
                                }
                                if (whetherHaveDriverScheduleExactlyAsSameDriverSchedule_s == false) {
                                    whetherAllDriverScheduleAreSame = false;
                                    isSameSolution = false;
                                    System.out.println("the current two solutions are different, as there is no driver schedule_" + s + " in the parameter solution");
                                    break;
                                }
                            }

                        }
                    }
                }
            }
        }
        return isSameSolution;
    }


    public boolean whetherSolutionSatisfyCnstChangeVehicleFromNormalToCombinedTrips(){ //cnst(27)
        int x_ijd=0;
        int x_ijv=0;
        int o_jd=0;
        int l_jv=0;
        int y_ijd=0;
        boolean whetherSatisfyCnstChangeNormalToCombine=false;
        for (int d = 0; d < this.driverSchedules.size(); d++) {
            DriverSchedule driverSchedule =this.driverSchedules.get(d);
            for (int v = 0; v <this.vehicleRoutes.size(); v++) {
                VehicleRoute vehicleRoute=this.vehicleRoutes.get(v);
                for (int i = 0; i < this.instance.getNbTrips(); i++) {
                    if (instance.getTrip(i).getNbVehicleNeed() == 1) {
                        Trip normalTrip=instance.getTrip(i);
                        int idNormalTrip=normalTrip.getIdOfTrip();
                        for (int j = 0; j < this.instance.getNbTrips(); j++) {
                            if (instance.getTrip(j).getNbVehicleNeed() >= 2) {
                                if (driverSchedule.whetherTwoTripSuccessive_InDriverSchedule(i, j)) {//&& driverSchedule.whetherDriverOperate(i)==driverSchedule.whetherDriverOperate(j))
                                    x_ijd=1;
                                }
                                if(vehicleRoute.whetherTwoTripSuccessive_InVehicleRoute(i,j)){
                                    x_ijv=1;
                                }
                                Trip combineTrip=instance.getTrip(j);
                                int idCombineTrip=combineTrip.getIdOfTrip();
                                for(int c=0;c<this.combinedInformationArrayList.size();c++){
                                    CombinedInformation combinedInformation = this.combinedInformationArrayList.get(c);
                                    if(combinedInformation.getIdCombinedTrip()==idCombineTrip){
                                        if(combinedInformation.whetherVehicleLeadingInCurrentCombineTrip(v)){
                                            l_jv=1;
                                        }
                                        if(combinedInformation.whetherDriverDrivingInCurrentCombineTrip(d)){
                                            o_jd=1;
                                        }
                                    }
                                }

                                boolean whetherDriving1=false;
                                boolean whetherDriving2=false;

                                for(int w=0; w<driverSchedule.getTripWithWorkingStatuses().size(); w++){
                                    TripWithWorkingStatus tripWithWorkingStatus = driverSchedule.getTripWithWorkingStatuses().get(w);
                                    if(tripWithWorkingStatus.getIdOfTrip()==idNormalTrip){
                                        whetherDriving1=tripWithWorkingStatus.isWhetherDriving();

                                    }
                                    if(tripWithWorkingStatus.getIdOfTrip()==idCombineTrip){
                                        whetherDriving2=tripWithWorkingStatus.isWhetherDriving();
                                    }

                                }
                                if((whetherDriving1!=whetherDriving2)
                                        ||(vehicleRoute.isTripPresent(normalTrip)!=vehicleRoute.isTripPresent(combineTrip))
                                ){
                                    y_ijd=1;
                                }
                                int leftValue=x_ijd+x_ijv+o_jd;
                                int rightValue=2+l_jv+y_ijd;
                                if(leftValue<=rightValue){
                                    whetherSatisfyCnstChangeNormalToCombine=true;
                                }
                            }
                        }
                    }
                }
            }
        }
        return whetherSatisfyCnstChangeNormalToCombine;
    }

    public boolean whetherSolutionSatisfyCnstChangeVehicleFromCombinedToCombinedTrips(){//cnst 28
        int x_ijd=0;
        int x_ijv=0;

        int o_id=0;
        int o_jd=0;

        int l_iv=0;
        int l_jv=0;

        int y_ijd=0;
        boolean whetherSatisfyCnstChangeCombineToCombine=false;
        for (int d = 0; d < this.driverSchedules.size(); d++) {
            DriverSchedule driverSchedule =this.driverSchedules.get(d);
            for (int v = 0; v <this.vehicleRoutes.size(); v++) {
                VehicleRoute vehicleRoute=this.vehicleRoutes.get(v);
                for (int i = 0; i < this.instance.getNbTrips(); i++) {
                    if (instance.getTrip(i).getNbVehicleNeed()>1.99) {
                        Trip combineTrip_1=instance.getTrip(i);
                        int idCombineTrip_1=combineTrip_1.getIdOfTrip();
                        for (int j = 0; j < this.instance.getNbTrips(); j++) {
                            if (instance.getTrip(j).getNbVehicleNeed()>1.99) {
                                Trip combineTrip_2=instance.getTrip(j);
                                int idCombineTrip_2=combineTrip_2.getIdOfTrip();

                                if (driverSchedule.whetherTwoTripSuccessive_InDriverSchedule(i, j)) {//&& driverSchedule.whetherDriverOperate(i)==driverSchedule.whetherDriverOperate(j))
                                    x_ijd=1;
                                }
                                if(vehicleRoute.whetherTwoTripSuccessive_InVehicleRoute(i,j)){
                                    x_ijv=1;
                                }

                                for(int c=0;c<this.combinedInformationArrayList.size();c++){
                                    CombinedInformation combinedInformation = this.combinedInformationArrayList.get(c);
                                    if(combinedInformation.getIdCombinedTrip()==idCombineTrip_1){
                                        if(combinedInformation.whetherVehicleLeadingInCurrentCombineTrip(v)){
                                            l_iv=1;
                                        }
                                        if(combinedInformation.whetherDriverDrivingInCurrentCombineTrip(d)){
                                            o_id=1;
                                        }
                                    }

                                    if(combinedInformation.getIdCombinedTrip()==idCombineTrip_2){
                                        if(combinedInformation.whetherVehicleLeadingInCurrentCombineTrip(v)){
                                            l_jv=1;
                                        }
                                        if(combinedInformation.whetherDriverDrivingInCurrentCombineTrip(d)){
                                            o_jd=1;
                                        }
                                    }
                                }

                                boolean whetherDriving1=false;
                                boolean whetherDriving2=false;


                                for(int w=0; w<driverSchedule.getTripWithWorkingStatuses().size(); w++){
                                    TripWithWorkingStatus tripWithWorkingStatus = driverSchedule.getTripWithWorkingStatuses().get(w);
                                    if(tripWithWorkingStatus.getIdOfTrip()==idCombineTrip_1){
                                        whetherDriving1=tripWithWorkingStatus.isWhetherDriving();

                                    }
                                    if(tripWithWorkingStatus.getIdOfTrip()==idCombineTrip_2){
                                        whetherDriving2=tripWithWorkingStatus.isWhetherDriving();
                                    }

                                }
                                if((whetherDriving1 !=whetherDriving2)
                                        ||(vehicleRoute.isTripPresent(combineTrip_1)!=vehicleRoute.isTripPresent(combineTrip_2))
                                ){
                                    y_ijd=1;
                                }
                                int leftValue=x_ijd+x_ijv+o_jd+l_iv;
                                int rightValue=3+y_ijd+l_jv;

                                if(leftValue<=rightValue){
                                    whetherSatisfyCnstChangeCombineToCombine=true;
                                }
                            }
                        }
                    }
                }
            }
        }
        return whetherSatisfyCnstChangeCombineToCombine;
    }

    public boolean whetherSolutionSatisfyCnstVehicleChangeFromCombinedToNormalTrip(){//cnst 30
        int x_ijd=0;
        int x_ijv=0;
        int o_id=0;
        int l_iv=0;
        int y_ijd=0;
        boolean whetherSatisfyCnstChangeCombineToNormal=false;
        for (int d = 0; d < this.driverSchedules.size(); d++) {
            DriverSchedule driverSchedule =this.driverSchedules.get(d);
            for (int v = 0; v <this.vehicleRoutes.size(); v++) {
                VehicleRoute vehicleRoute=this.vehicleRoutes.get(v);
                for (int i = 0; i < this.instance.getNbTrips(); i++) {
                    if (instance.getTrip(i).getNbVehicleNeed()>1.99) {
                        Trip combineTrip=instance.getTrip(i);
                        int idCombineTrip=combineTrip.getIdOfTrip();
                        for (int j = 0; j < this.instance.getNbTrips(); j++) {
                            if (instance.getTrip(j).getNbVehicleNeed() == 1) {
                                if (driverSchedule.whetherTwoTripSuccessive_InDriverSchedule(i, j)) {//&& driverSchedule.whetherDriverOperate(i)==driverSchedule.whetherDriverOperate(j))
                                    x_ijd=1;
                                }
                                if(vehicleRoute.whetherTwoTripSuccessive_InVehicleRoute(i,j)){
                                    x_ijv=1;
                                }
                                Trip normalTrip=instance.getTrip(j);
                                int idNormalTrip=normalTrip.getIdOfTrip();

                                for(int c=0;c<this.combinedInformationArrayList.size();c++){
                                    CombinedInformation combinedInformation = this.combinedInformationArrayList.get(c);
                                    if(combinedInformation.getIdCombinedTrip()==idCombineTrip){
                                        if(combinedInformation.whetherVehicleLeadingInCurrentCombineTrip(v)){
                                            l_iv=1;
                                        }
                                        if(combinedInformation.whetherDriverDrivingInCurrentCombineTrip(d)){
                                            o_id=1;
                                        }
                                    }
                                }

                                boolean whetherDriving1=false;
                                boolean whetherDriving2=false;

                                for(int w=0; w<driverSchedule.getTripWithWorkingStatuses().size(); w++){
                                    TripWithWorkingStatus tripWithWorkingStatus = driverSchedule.getTripWithWorkingStatuses().get(w);
                                    if(tripWithWorkingStatus.getIdOfTrip()==idCombineTrip){
                                        whetherDriving1=tripWithWorkingStatus.isWhetherDriving();
                                    }
                                    if(tripWithWorkingStatus.getIdOfTrip()==idNormalTrip){
                                        whetherDriving2=tripWithWorkingStatus.isWhetherDriving();

                                    }
                                }

                                if((whetherDriving1!=whetherDriving2)
                                        ||(vehicleRoute.isTripPresent(combineTrip)!=vehicleRoute.isTripPresent(normalTrip))
                                ){
                                    y_ijd=1;
                                }
                                int leftValue=o_id+x_ijd+l_iv;
                                int rightValue=2+x_ijv+y_ijd;
                                if(leftValue<=rightValue){
                                    whetherSatisfyCnstChangeCombineToNormal=true;
                                }
                            }
                        }
                    }
                }
            }
        }
        return whetherSatisfyCnstChangeCombineToNormal;
    }


    @Override
    public String toString() {
        String s =
                "Solution{" +
                        "nameOfSolution='" + nameOfSolution + '\'' +
                        ", nbVehicles=" + nbVehicles +
                        ", nbDrivers=" + nbDrivers +
                        ", totalCost=" + totalCostInSolutionFile + "\n";
        for (int v = 0; v < nbVehicles; v++) {
            s += vehicleRoutes.get(v) + "\n";
        }

        for (int d = 0; d < nbDrivers; d++) {
            s += driverSchedules.get(d) + "\n";
        }

        for (int c = 0; c < instance.getNbCombinedTrips(); c++) {
            s += combinedInformationArrayList.get(c) + "\n";

        }
        return s;
    }

    public static void main(String[] args) throws IOException {
        InstanceReader reader = new InstanceReader("inst_nbCity05_Size180_Day1_nbTrips300_combPer0.25.txt");//test vehicle example

        Instance instance = reader.readFile(); //this will  read the file
        System.out.println(instance);

        SolutionReader solutionReader = new SolutionReader("SomeConstarints_solution_inst_nbCity05_Size180_Day1_nbTrips300_combPer0.25.txt", instance);
        Solution solution = solutionReader.readFile();

        System.out.println("whether solution satisfy combine to combine "+ solution.whetherSolutionSatisfyCnstChangeVehicleFromCombinedToCombinedTrips());
        System.out.println("whether solution satisfy normal to combine "+ solution.whetherSolutionSatisfyCnstChangeVehicleFromNormalToCombinedTrips());
        System.out.println("whether solution satisfy combine to normal " + solution.whetherSolutionSatisfyCnstVehicleChangeFromCombinedToNormalTrip());

//        SolutionReader solutionReader_p = new SolutionReader("solution_inst_nbCity05_Size180_Day1_nbTrips050_combPer0.0.txt", instance);
//        Solution solution_p = solutionReader_p.readFile();
//
        System.out.println(solution);
        System.out.println("Is solution feasible? " + solution.isFeasible(true));
        System.out.println("solution for driver cost " +solution.calculateTotalCostForDrivers());
        System.out.println("solution for vehicle cost "+solution.calculateTotalCostForVehicles());
        System.out.println("solution for the total cost "+ solution.getTotalCostOfSolutionByCalculation());
        System.out.println();
        System.out.println("whether solution cost is the same as file"+solution.isTotalCostSameAsFile());
//        System.out.println(solution.getDriverSchedules().get(21).isWorkingTimeSatisfied());
//
//        System.out.println("whether solution is the same" + solution.whetherSameSolution(solution_p));
    }
}
