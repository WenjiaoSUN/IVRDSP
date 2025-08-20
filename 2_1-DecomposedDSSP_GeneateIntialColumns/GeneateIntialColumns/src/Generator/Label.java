package Generator;

import Instance.Instance;
import Instance.Depot;
import Instance.InstanceReader;
import Instance.Trip;

import java.util.ArrayList;
import java.util.List;

public class Label {
    private Instance instance;
    private Trip startingTrip;//original trip
    private Trip trip;//current trip
    private ArrayList<Trip> sequenceOfTrips;
    private double cost;
    private double totalDrivingTime;
    private double totalWorkingTime;
    private int endId;

    public Label(Instance instance, Trip startingTrip) {
        this.instance = instance;
        this.startingTrip=startingTrip;
        this.trip = null;
        this.cost = 0;
        this.totalDrivingTime = 0;
        this.totalWorkingTime = 0;
        this.sequenceOfTrips = new ArrayList<>();
        this.endId = -1;// means there is no good ends for this starting Trip
    }

    public Trip getTrip() {
        return trip;
    }

    public double getCost() {
        return cost;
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

    public boolean isDominated(Label label1, Label label2){
        boolean whetherLabel1IsDominatedLabel2 =false;//non-dominated
        if(label1.getCost()<=label2.getCost()
                &&label1.getTotalWorkingTime()>=label2.getTotalWorkingTime()
                &&label1.totalDrivingTime>=label2.getTotalWorkingTime()){
            whetherLabel1IsDominatedLabel2=true;
        }
        return whetherLabel1IsDominatedLabel2;
    }

    public  List<Label> getNonDominatedLabels(List<Label> labels) {
        List<Label> nonDominatedLabels = new ArrayList<>();

        for (Label label : labels) {
            boolean isDominated = false;
            List<Label> dominatedLabels = new ArrayList<>();

            for (Label existingLabel : nonDominatedLabels) {
                if (isDominated(label, existingLabel)) {
                    isDominated = true;
                    break;
                } else if (isDominated(existingLabel, label)) {
                    dominatedLabels.add(existingLabel);
                }
            }

            if (!isDominated) {
                nonDominatedLabels.removeAll(dominatedLabels);
                nonDominatedLabels.add(label);
            }
        }

        return nonDominatedLabels;
    }

    public Label extend(Trip trip){
        Label newLabel=new Label(this.instance,this.startingTrip);
        //case1: consider extend to the end point
        if(trip==null){
            if(this.trip.getIdOfEndCity()!=this.startingTrip.getIdOfStartCity()){
                return null;
            }
            newLabel.cost=this.getCost();
            newLabel.totalDrivingTime=this.getTotalDrivingTime();
            newLabel.totalWorkingTime=this.getTotalWorkingTime();
            newLabel.sequenceOfTrips= new ArrayList<>(this.sequenceOfTrips);
            for(int p=0;p<instance.getNbDepots();p++){
                Depot depot=instance.getDepot(p);
                if(depot.getIdOfCityAsDepot()==this.startingTrip.getIdOfStartCity()){
                    newLabel.endId=depot.getIndexOfDepotAsEndingPoint();
                }

            }

            return newLabel;
        }
        //case2: consider this is the starting point
        if(this.sequenceOfTrips.isEmpty()){
            if(!trip.equals(this.startingTrip)){
                return null;
            }
            newLabel.cost=0;
            newLabel.totalDrivingTime=trip.getArrivalTime()-trip.getDepartureTime();
            newLabel.totalWorkingTime= trip.getArrivalTime()-trip.getDepartureTime();

            newLabel.sequenceOfTrips.add(trip);
            newLabel.trip=trip;
            return newLabel;
        }
        //case3: general case, add trip after the last predecessor
        //judge whether the current trip can be extended to the parameter trip, which means the two trips can be connected
        //if it could extend, update the label
        //otherwise, it will return null;
        if(instance.getConnectionTime(this.trip.getIdOfTrip(),trip.getIdOfTrip())==Double.MAX_VALUE) {
            return null;
        }
        newLabel.cost=this.getCost()+instance.getIdleTimeCostForDriver(this.trip.getIdOfTrip(),trip.getIdOfTrip());
        newLabel.totalDrivingTime=this.getTotalDrivingTime()+trip.getArrivalTime()-trip.getDepartureTime();
        newLabel.totalWorkingTime=this.getTotalWorkingTime()+instance.getConnectionTime(this.trip.getIdOfTrip(),trip.getIdOfTrip())
                +trip.getArrivalTime()-trip.getDepartureTime();

        newLabel.sequenceOfTrips= new ArrayList<>(this.sequenceOfTrips);
        newLabel.sequenceOfTrips.add(trip);
        newLabel.trip=trip;
        return  newLabel;
    }

    @Override
    public String toString() {
        return "Label{" +
                "trip=" + trip +
                ", sequenceOfTrips=" + sequenceOfTrips +
                ", cost=" + cost +
                ", totalDrivingTime=" + totalDrivingTime +
                ", totalWorkingTime=" + totalWorkingTime +
                '}';
    }

    public static void main(String[] args) {
        InstanceReader reader = new InstanceReader("inst_nbCity05_Size180_Day3_nbTrips300_combPer0.1.txt");//test vehicle example

        Instance instance = reader.readFile(); //this will  read the file
        System.out.println(instance);
//        Trip trip1=instance.getTrip(0);
//        System.out.println(trip1);
        Label label= new Label(instance,instance.getTrip(0));
        Label label1=label.extend(instance.getTrip(0));
        System.out.println(label1);
//        Label label1=label.extend(trip1);
//
//        System.out.println(label1);

    }

}
