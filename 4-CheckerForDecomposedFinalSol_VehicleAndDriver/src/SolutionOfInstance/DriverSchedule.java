package SolutionOfInstance;

import Instance.Trip;
import Instance.Instance;
import Instance.Depot;
import Instance.*;

import java.io.IOException;
import java.util.ArrayList;

public class DriverSchedule {
    private Instance instance;
    private int idDriver;
    private int nbTrips;
    private int idStartDepot;
    private ArrayList<TripWithWorkingStatus> tripWithWorkingStatuses;

    public DriverSchedule(Instance instance, int idDriver, int nbTrips, int idStartDepot) {
        this.instance = instance;
        this.idDriver = idDriver;
        this.nbTrips = nbTrips;
        this.idStartDepot = idStartDepot;
        this.tripWithWorkingStatuses = new ArrayList<>();
    }

    public void addTripWithWorkingStatus(TripWithWorkingStatus tripWithWorkingStatus) {
        this.tripWithWorkingStatuses.add(tripWithWorkingStatus);
    }

    public int getIdDriver() {
        return idDriver;
    }

    public int getNbTrips() {
        return nbTrips;
    }

    public int getIdStartDepot() {
        return idStartDepot;
    }

    public ArrayList<TripWithWorkingStatus> getTripWithWorkingStatuses() {
        return tripWithWorkingStatuses;
    }

    //the following part is help to check feasibility of solution
    public boolean isTripPresent(Trip trip) {
        boolean isTripPresent = false;
        for (int t = 0; t < this.tripWithWorkingStatuses.size(); t++) {
            TripWithWorkingStatus tripWithWorkingStatus = this.tripWithWorkingStatuses.get(t);
            int idTripWithWorkStatus = tripWithWorkingStatus.getIdOfTrip();
            if (trip.getIdOfTrip() == idTripWithWorkStatus) {
                isTripPresent = true;
            }
        }
        return isTripPresent;
    }


    public boolean isWorkingTimeSatisfied() {
        boolean isWorkingTimeSatisfied = false;
        double time_finalArrival = this.tripWithWorkingStatuses.get(nbTrips - 1).getArrivalTime();
        double time_firstDeparture = this.tripWithWorkingStatuses.get(0).getDepartureTime();
        double totalWorkingTime = time_finalArrival - time_firstDeparture;
        if (totalWorkingTime <= instance.getMaxWorkingTime()) {
            isWorkingTimeSatisfied = true;
        }
        return isWorkingTimeSatisfied;
    }

    public boolean isDrivingTimeSatisfied() {
        boolean isDrivingTimeSatisfied = false;
        double totalDrivingTime = 0;
        for (int t = 0; t < nbTrips; t++) {
            TripWithWorkingStatus tripWithWorkingStatus = this.tripWithWorkingStatuses.get(t);
            boolean whetherDrive = tripWithWorkingStatus.isWhetherDriving();
            if (whetherDrive == true) {
                double departureTime = tripWithWorkingStatus.getDepartureTime();
                double arrivalTime = tripWithWorkingStatus.getArrivalTime();
                totalDrivingTime = totalDrivingTime + (arrivalTime - departureTime);
            }
        }
        if (totalDrivingTime <= instance.getMaxDrivingTime()) {
            isDrivingTimeSatisfied = true;
        }
        return isDrivingTimeSatisfied;
    }

    public boolean isArrivedOriginalDepot() {
        boolean isArriveOriginalDepot = false;
        int idEndCityInFinalTrip = this.tripWithWorkingStatuses.get(nbTrips - 1).getIdOfEndCity();
        Depot startDepot = instance.getDepot(this.idStartDepot);
        int idStartCity = startDepot.getIdOfCityAsDepot();
        if (idEndCityInFinalTrip == idStartCity) {
            isArriveOriginalDepot = true;
        }
        return isArriveOriginalDepot;
    }


    public boolean whetherDriverScheduleIsSame(DriverSchedule driverSchedule) {
        boolean whetherScheduleSame = true;
        if (this.getNbTrips() != driverSchedule.getNbTrips()) {
            whetherScheduleSame = false;
//            System.out.println("Two driver schedules have different number of trips");
        } else {// the two driver schedule have the same number of trips
            if (this.getIdStartDepot() != driverSchedule.getIdStartDepot()) {
                whetherScheduleSame = false;
//                System.out.println("two vehicle routes have different starting depots");
            } else {// now the two driver schedules have same number of trips and same id of the starting depot
                //start compare the trips in the vehicle routes
                for (int t = 0; t < this.getTripWithWorkingStatuses().size(); t++) {
                    TripWithWorkingStatus tripWithWorkingStatus_t = this.tripWithWorkingStatuses.get(t);
                    //check the parameter driverSchedule whether have the same trip at the same index
                    for (int tt = 0; tt < driverSchedule.getNbTrips(); tt++) {
                        TripWithWorkingStatus tripWithWorkingStatus_tt = driverSchedule.getTripWithWorkingStatuses().get(tt);
                        if (tt == t && (tripWithWorkingStatus_t.equals(tripWithWorkingStatus_tt))) {
                            whetherScheduleSame = false;
//                            System.out.println("trip with index_" + t + " in current driver schedule is " + tripWithWorkingStatus_t +
//                                    "is different from the parameter driver schedule" + tripWithWorkingStatus_tt);
                        }
                    }
                }
            }
        }
        return whetherScheduleSame;
    }

    public boolean whetherTwoTripSuccessive_InDriverSchedule(int firstId, int secondId) {
        Boolean whetherTwoTripSuccessiveExistInSchedule = false;
        for (int i = 0; i < this.tripWithWorkingStatuses.size() - 1; i++) {
            if (this.tripWithWorkingStatuses.get(i).getIdOfTrip() == firstId && this.tripWithWorkingStatuses.get(i + 1).getIdOfTrip() == secondId) {
                whetherTwoTripSuccessiveExistInSchedule = true;
            }
        }
        return whetherTwoTripSuccessiveExistInSchedule;
    }


    @Override
    public String toString() {
        return "DriverSchedule{" +
                "Driver_" + idDriver +
                ", nbTrips=" + nbTrips +
                ", idStaDepot=" + idStartDepot +
                ", tripWithWorkingStatuses=" + tripWithWorkingStatuses +
                '}';
    }

    public static void main(String[] args) throws IOException {
        InstanceReader reader = new InstanceReader("inst_nbCity05_Size180_Day1_nbTrips300_combPer0.15.txt");//test vehicle example

        Instance instance = reader.readFile(); //this will  read the file
        System.out.println(instance);

        SolutionReader solutionReader = new SolutionReader("solution_inst_nbCity05_Size180_Day1_nbTrips300_combPer0.15.txt", instance);
        Solution solution = solutionReader.readFile();
        System.out.println(solution);
        System.out.println("Is solution feasible? " + solution.isFeasible(true));
        System.out.println(solution.calculateTotalCostForDrivers());
        System.out.println(solution.calculateTotalCostForVehicles());
        System.out.println(solution.isTotalCostSameAsFile());
        System.out.println();
    }
}
