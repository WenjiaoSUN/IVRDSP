package Generator;

import Instance.Instance;
import Instance.Depot;
import Instance.InstanceReader;
import Instance.Trip;
import Instance.TripWithWorkingStatus;

import java.util.ArrayList;
import java.util.HashSet;

public class Label {
    private Instance instance;
    private Trip startingTrip;//original trip
    private Trip trip;//current trip
    private boolean whetherDriving;//current working status of this trip
    private ArrayList<Trip> sequenceOfTrips;
    private ArrayList<TripWithWorkingStatus> sequenceOfTripsWithWorkingStatus;

    private HashSet visitedTripId;

    private HashSet limitedTripId;

    private double totalPathCost;
    private double totalReducedCost;
    private double totalDrivingTime;
    private double totalWorkingTime;
    private int endId;

    private double lameda;

    private double beta;

    private double zeta;

    private double gamma;


    public Label(Instance instance, Trip startingTrip) {
        this.instance = instance;
        this.startingTrip = startingTrip;
        this.trip = null;
        this.whetherDriving = false;
        this.totalReducedCost = Double.MAX_VALUE;
        this.totalDrivingTime = 0;
        this.totalWorkingTime = 0;
        this.totalPathCost = 0;
        this.sequenceOfTrips = new ArrayList<>();
        this.sequenceOfTripsWithWorkingStatus = new ArrayList<>();
        this.visitedTripId = new HashSet<>();
        this.limitedTripId = new HashSet<>();
        this.endId = -1;// means there is no good ends for this starting Trip
    }

    public Trip getTrip() {
        return trip;
    }

    public double getTotalPathCost() {
        return totalPathCost;
    }

    public double getTotalReducedCostCost() {
        return totalReducedCost;
    }

    public double getTotalDrivingTime() {
        return totalDrivingTime;
    }

    public double getTotalWorkingTime() {
        return totalWorkingTime;
    }

    public int getEndId() {
        return endId;
    }

    public ArrayList<Trip> getSequenceOfTrips() {
        return sequenceOfTrips;
    }

    public boolean isWhetherDriving() {
        return whetherDriving;
    }

    public ArrayList<TripWithWorkingStatus> getSequenceOfTripsWithWorkingStatus() {
        return sequenceOfTripsWithWorkingStatus;
    }

    public HashSet getVisitedTripId() {
        return visitedTripId;
    }

    public HashSet getLimitedTripId() { return limitedTripId; }

    public Label extend(Trip trip, boolean whetherDriving) {
        Label newLabel = new Label(this.instance, this.startingTrip);
        //case1: consider extend to the end point
        if (trip == null) {
            if (this.trip.getIdOfEndCity() != this.startingTrip.getIdOfStartCity()) {
                return null;
            }
            newLabel.whetherDriving = this.whetherDriving;
            newLabel.totalPathCost = this.totalPathCost;
            newLabel.totalReducedCost = this.getTotalReducedCostCost();
            newLabel.totalDrivingTime = this.getTotalDrivingTime();
            newLabel.totalWorkingTime = this.getTotalWorkingTime();
            newLabel.sequenceOfTrips = new ArrayList<>(this.sequenceOfTrips);
            newLabel.sequenceOfTripsWithWorkingStatus = new ArrayList<>(this.sequenceOfTripsWithWorkingStatus);

            newLabel.visitedTripId = new HashSet(this.visitedTripId);
            newLabel.limitedTripId = new HashSet(this.limitedTripId);

            for (int p = 0; p < instance.getNbDepots(); p++) {
                Depot depot = instance.getDepot(p);
                if (depot.getIdOfCityAsDepot() == this.startingTrip.getIdOfStartCity()) {
                    newLabel.endId = depot.getIndexOfDepotAsEndingPoint();
                }
            }
            return newLabel;
        }

        //case2: consider this is the starting point
        if (this.sequenceOfTrips.isEmpty()) {
            if (!trip.equals(this.startingTrip)) {
                return null;
            }
            newLabel.trip = trip;
            newLabel.whetherDriving = whetherDriving;
            newLabel.totalPathCost = 0;
            newLabel.totalReducedCost = 0;

            if (whetherDriving) {
                newLabel.totalDrivingTime = trip.getArrivalTime() - trip.getDepartureTime();
            } else {
                newLabel.totalDrivingTime = 0;
            }

            newLabel.totalWorkingTime = trip.getArrivalTime() - trip.getDepartureTime();
            newLabel.sequenceOfTrips.add(trip);

            newLabel.visitedTripId.add(trip.getIdOfTrip());

            for(int i=0;i<instance.getNbTrips();i++){
                if(this.trip!=null){
                    int idOfCurrentTrip=this.trip.getIdOfTrip();
                    for(int j=0;j<instance.getNbTrips();j++){
                        Trip followerTrip=instance.getTrip(j);
                        double departureTimeOfFollowerTrip=followerTrip.getDepartureTime();
                        double arrivalTimeOfFollowerTrip=followerTrip.getArrivalTime();
                        double durationOfFollowerTrip=arrivalTimeOfFollowerTrip-departureTimeOfFollowerTrip;
                        int idOfFollowerTrip=instance.getTrip(j).getIdOfTrip();
                        if(instance.getConnectionTime(idOfCurrentTrip,idOfFollowerTrip)<instance.getMaxPlanTime()){
                            if(this.getTotalDrivingTime()+durationOfFollowerTrip>instance.getMaxDrivingTime()||
                                    this.getTotalWorkingTime()+arrivalTimeOfFollowerTrip-this.trip.getArrivalTime()>instance.getMaxWorkingTime()){
                                newLabel.limitedTripId.add(idOfFollowerTrip);
                            }
                        }
                    }

                }

            }
            newLabel.limitedTripId.add(newLabel.visitedTripId);//这里将已经访问的点也合并到由于资源限制的点集合中

            TripWithWorkingStatus tripWithWorkingStatus = new TripWithWorkingStatus(trip, whetherDriving);
            newLabel.sequenceOfTripsWithWorkingStatus.add(tripWithWorkingStatus);

            System.out.println("here is my first new label " + newLabel);
            return newLabel;
        }
        //case3: general case, add trip after the last predecessor
        //judge whether the current trip can be extended to the parameter trip, which means the two trips can be connected
        //if it could extend, update the label
        //otherwise, it will return null;
        if (instance.getConnectionTime(this.trip.getIdOfTrip(), trip.getIdOfTrip()) == Double.MAX_VALUE) {
            return null;
        }
        newLabel.trip = trip;
        newLabel.whetherDriving = whetherDriving;
        newLabel.totalPathCost = this.totalPathCost + instance.getIdleTimeCostForDriver(this.trip.getIdOfTrip(), trip.getIdOfTrip());

        //System.out.println("here is the current sequence with working status"+this.sequenceOfTripsWithWorkingStatus);

        TripWithWorkingStatus tripWithWorkingStatusFormer = this.getSequenceOfTripsWithWorkingStatus().get(this.sequenceOfTripsWithWorkingStatus.size() - 1);
        boolean whetherDrivingFormer = tripWithWorkingStatusFormer.getDrivingStatus();

        TripWithWorkingStatus tripWithWorkingStatusLatter = new TripWithWorkingStatus(trip, whetherDriving);

        if (whetherDrivingFormer == true && whetherDriving == true) {//case 1 both trip driving
            newLabel.totalDrivingTime = this.getTotalDrivingTime() + trip.getArrivalTime() - trip.getDepartureTime();
            if (instance.getConnectionTime(this.trip.getIdOfTrip(), trip.getIdOfTrip()) == instance.getShortConnectionTimeForDriver()) {//the current trip and try to extended one is short connection
                newLabel.totalReducedCost = totalReducedCost + instance.getIdleTimeCostForDriver(this.trip.getIdOfTrip(), trip.getIdOfTrip())
                        - lameda - beta - zeta;
            } else {//not short connection
                newLabel.totalReducedCost = totalReducedCost + instance.getIdleTimeCostForDriver(this.trip.getIdOfTrip(), trip.getIdOfTrip())
                        - lameda - beta;
            }

        } else if (whetherDrivingFormer == true && whetherDriving == false) {//case 2: driving  then become passenger
            newLabel.totalDrivingTime = this.getTotalDrivingTime();
            if (instance.getConnectionTime(this.trip.getIdOfTrip(), trip.getIdOfTrip()) == instance.getShortConnectionTimeForDriver()) {//the current trip and try to extended one is short connection
                newLabel.totalReducedCost = totalReducedCost + instance.getIdleTimeCostForDriver(this.trip.getIdOfTrip(), trip.getIdOfTrip())
                        + instance.getCostForChangeOver(this.trip.getIdOfTrip(), trip.getIdOfTrip())
                        - lameda - beta - zeta;
            } else {//not short connection
                newLabel.totalReducedCost = totalReducedCost + instance.getIdleTimeCostForDriver(this.trip.getIdOfTrip(), trip.getIdOfTrip())
                        + instance.getCostForChangeOver(this.trip.getIdOfTrip(), trip.getIdOfTrip())
                        - lameda - beta;
            }
        } else if (whetherDrivingFormer == false && whetherDriving == true) {

            newLabel.totalDrivingTime = this.getTotalDrivingTime() + trip.getArrivalTime() - trip.getDepartureTime();

            if (instance.getConnectionTime(this.trip.getIdOfTrip(), trip.getIdOfTrip()) == instance.getShortConnectionTimeForDriver()) {//the current trip and try to extended one is short connection
                //driver will drive in the following trip
                newLabel.totalReducedCost = totalReducedCost + instance.getIdleTimeCostForDriver(this.trip.getIdOfTrip(), trip.getIdOfTrip())
                        + instance.getCostForChangeOver(this.trip.getIdOfTrip(), trip.getIdOfTrip())
                        - lameda - zeta;
            } else {//not short connection
                newLabel.totalReducedCost = totalReducedCost + instance.getIdleTimeCostForDriver(this.trip.getIdOfTrip(), trip.getIdOfTrip())
                        + instance.getCostForChangeOver(this.trip.getIdOfTrip(), trip.getIdOfTrip())
                        - lameda;
            }

        } else if (whetherDrivingFormer == false && whetherDriving == false) {
            newLabel.totalDrivingTime = this.getTotalDrivingTime();
            if (instance.getConnectionTime(this.trip.getIdOfTrip(), trip.getIdOfTrip()) == instance.getShortConnectionTimeForDriver()) {//the current trip and try to extended one is short connection
                //driver will drive in the following trip
                newLabel.totalReducedCost = totalReducedCost + instance.getIdleTimeCostForDriver(this.trip.getIdOfTrip(), trip.getIdOfTrip())
                        - lameda - zeta;
            } else {//not short connection
                newLabel.totalReducedCost = totalReducedCost + instance.getIdleTimeCostForDriver(this.trip.getIdOfTrip(), trip.getIdOfTrip())
                        - lameda;
            }

        }

        newLabel.totalWorkingTime = this.getTotalWorkingTime() + instance.getConnectionTime(this.trip.getIdOfTrip(), trip.getIdOfTrip())
                + trip.getArrivalTime() - trip.getDepartureTime();

        newLabel.sequenceOfTrips = new ArrayList<>(this.sequenceOfTrips);
        newLabel.sequenceOfTrips.add(trip);

        newLabel.visitedTripId = new HashSet<>(this.visitedTripId);
        newLabel.visitedTripId.add(trip.getIdOfTrip());

        for(int i=0;i<instance.getNbTrips();i++){
            int idOfCurrentTrip=this.trip.getIdOfTrip();
            for(int j=0;j<instance.getNbTrips();j++){
                Trip followerTrip=instance.getTrip(j);
                double departureTimeOfFollowerTrip=followerTrip.getDepartureTime();
                double arrivalTimeOfFollowerTrip=followerTrip.getArrivalTime();
                double durationOfFollowerTrip=arrivalTimeOfFollowerTrip-departureTimeOfFollowerTrip;
                int idOfFollowerTrip=instance.getTrip(j).getIdOfTrip();
                if(instance.getConnectionTime(idOfCurrentTrip,idOfFollowerTrip)<instance.getMaxPlanTime()){
                    if(this.getTotalDrivingTime()+durationOfFollowerTrip>instance.getMaxDrivingTime()||
                            this.getTotalWorkingTime()+arrivalTimeOfFollowerTrip-this.trip.getArrivalTime()>instance.getMaxWorkingTime()){
                        newLabel.limitedTripId.add(idOfFollowerTrip);
                    }
                }
            }
        }
        newLabel.limitedTripId.add(newLabel.visitedTripId);

        newLabel.sequenceOfTripsWithWorkingStatus = new ArrayList<>(this.sequenceOfTripsWithWorkingStatus);
        newLabel.sequenceOfTripsWithWorkingStatus.add(tripWithWorkingStatusLatter);

        return newLabel;
    }


    public boolean whetherThisDominates(Label label) {

        if(label==null){
            System.out.println("we can not compare to a null label");
        }
        if(this.visitedTripId.size()!=label.visitedTripId.size()){
            System.out.println("these two label are in different sizes");
        }
        if(this.visitedTripId.size()==label.visitedTripId.size()&&this.isWhetherDriving()!=label.isWhetherDriving()){
            System.out.println("these two labels are the same size but different working status");
        }
        boolean whetherThisDominates = false;//
            if (this!=null&&label!= null&&(!label.equals(this))) {
                System.out.println("this label 1: "+this);
                System.out.println("that label 2: "+label);
                ArrayList<TripWithWorkingStatus> intersection=this.sequenceOfTripsWithWorkingStatus;
                intersection.retainAll(label.sequenceOfTripsWithWorkingStatus);

                if (
                        this.isWhetherDriving()==label.isWhetherDriving()// current working status is the same as other label
                        &&
//                      this.getTotalReducedCostCost() <= label.getTotalReducedCostCost()//current reduced cost is less than label
//                      &&
                        this.getTotalDrivingTime() <= label.getTotalDrivingTime()//current working time is less than the other label
                        && this.getTotalWorkingTime() <= label.getTotalWorkingTime()//current working time is strict less than the other label
                        && label.limitedTripId.containsAll(this.limitedTripId) // trip of this label is the subset of the comparing label
                        && intersection.equals(this.sequenceOfTripsWithWorkingStatus)
                   ) {
                    whetherThisDominates = true;
                    System.out.println("this label "+this+"dominates and  label"+label);
                    System.out.println("label1: "+this+"\n label2:"+label+" \n intersection"+intersection);
                }
            }

        return whetherThisDominates;
    }

    @Override
    public String toString() {
        return "Label{" +
                "whetherDriving=" + whetherDriving +
                ", visitedTripId=" + visitedTripId +
                ", limitedTripId=" + limitedTripId +
                ", totalDrivingTime=" + totalDrivingTime +
                ", totalWorkingTime=" + totalWorkingTime +
                '}';
    }



    public int compareTo(Label label){
        if(this.getTotalReducedCostCost()<label.getTotalReducedCostCost()){
            return -1;
        } else if (this.getTotalReducedCostCost()>label.getTotalReducedCostCost()){
            return 1;
        } else {
            if (this.getTotalDrivingTime()<label.getTotalDrivingTime()){
                return -1;
            }else if (this.getTotalDrivingTime()>label.getTotalDrivingTime()){
                return 1;
            }
            else {
                if (this.getTotalWorkingTime() < label.getTotalWorkingTime()) {
                    return -1;
                }else if(this.getTotalWorkingTime() > label.getTotalWorkingTime()){
                    return 1;
                }
                else {
                    return this.trip.getIdOfTrip()-label.trip.getIdOfTrip();//Question: here what should I put?
                }
            }

        }
    }

    public static void main(String[] args) {
        InstanceReader reader = new InstanceReader("inst_nbCity05_Size180_Day3_nbTrips300_combPer0.1.txt");//test vehicle example

        Instance instance = reader.readFile(); //this will  read the file
        System.out.println(instance);
//        Trip trip1=instance.getTrip(0);
//        System.out.println(trip1);
        Label label = new Label(instance, instance.getTrip(0));
        Label label1 = label.extend(instance.getTrip(0), true);
        Label label2 = label.extend(instance.getTrip(0),false);
        System.out.println(label1);
        System.out.println(label2);
        System.out.println(label1.whetherThisDominates(label2));
//        Label label1=label.extend(trip1);
//
//        System.out.println(label1);

    }

}
