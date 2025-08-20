package PathsForDrivers;

import Instance.Instance;
import Instance.InstanceReader;
import Solution.TripWithDriveInfos;

import java.util.ArrayList;
/**
 * this will extend a label of this.trip  to a new label (Trip toTargetTrip),
 * in the label it will contain the cost and working time, which will increase follow by the add of the new trip in sequence
 * first special case when the toTargetTrip is the depot case
 * second special case when the toTargetTrip is the start Trip of the driver
 * general case we assume all the presedor  informatioin has already be known
 * */

public class Label {
    private TripWithDriveInfos tripWithDriveInfos;// current trip
    private Instance instance;
    private double cost;
    private double totalWorkingTime;
    private ArrayList<TripWithDriveInfos> sequenceOfTrips;
    private int idOfDriver;
    private int startIdOfDepot;//what is this start depot id of the driver label?
    private int endId;//what is this

    public Label(Instance instance, int idOfDriver) {
        this.tripWithDriveInfos = null;
        this.instance = instance;
        this.cost = 0;
        this.totalWorkingTime = 0;
        this.sequenceOfTrips = new ArrayList<>();
        this.idOfDriver = idOfDriver;
        this.startIdOfDepot = instance.getDriver(idOfDriver).getIdOfStartDepot();
        this.endId = -1; // default value ; means there is no end
    }


    public TripWithDriveInfos getExtendTrip() {
        return tripWithDriveInfos;
    }

    public int getIdOfDriver() {
        return idOfDriver;
    }

    public double getCost() {
        return cost;
    }

    public double getTotalWorkingTime() {
        return totalWorkingTime;
    }

    public ArrayList<TripWithDriveInfos> getSequenceOfTrips() {
        return sequenceOfTrips;
    }

    /**
     * try to extend the current label to ( next) Trip trip
     * one trip may has a lot of labels
     *
     * @param toTargetTrip the trip to add in that label (current)
     *            if it is null, add the end of crew
     * @return the extended label (if the arc exist)
     * or null if it is not possible to extend (there is no arc between the two legs)
     */
    public Label extend(TripWithDriveInfos toTargetTrip) {
        //this method will return a label, it extends the orginal trip this.trip to the target trip: (Trip trip)
        // from the current label (unique) to the parameter trip=====toTargetTrip,
        // We can get a new label(unique) because the former label is unique
        //Attention: we need to check whether there is an arc; if there is then we can extend, otherwise we couldn't extend
        Label newLabel = new Label(this.instance, this.idOfDriver);

        if (toTargetTrip == null) {
            //case 1: consider the end point
            // if trip could be the end trip of Driver,(it then could be extended to the trip==null)
            // then we modify the IdOfEnd, which means we need set endId to the correct value
            // otherwise, it will return null
            if(!this.instance.whetherDriverCanEndAtTrip(idOfDriver, this.tripWithDriveInfos.getIdOfTrip())){
                return null;
            }
            else {
                // because there is no new trip add to the sequence, so the newLabelWill end at the current one
                newLabel.cost = this.getCost();
                newLabel.totalWorkingTime = this.getTotalWorkingTime();

                /**
                 * "new ArrayList<>(this.sequenceOfTrips)" , which means you create a new Arraylist and you copy he whole path sequenceOfLeg in the meantime.
                 * so we don't use add to add the trip, because it may cause you don't know the former path，then we can get the sequence from just one label
                 */
                newLabel.sequenceOfTrips = new ArrayList<>(this.sequenceOfTrips);
                newLabel.endId = instance.getDriver(idOfDriver).getIdOfEndDepot();
                return newLabel;
            }
        }

        if (this.sequenceOfTrips.isEmpty()) {
            //case 2: consider the start point (which means this current label doesn't have pre-nodes )
            // if trip can be the start trip for crew, then we add the first trip starting from the startId
            // otherwise, it will return null;
            if(!this.instance.whetherDriverCanStartWithTrip(this.idOfDriver, toTargetTrip.getIdOfTrip())){
                return null;
            }
            else {
            newLabel.cost = 0;
            newLabel.totalWorkingTime = toTargetTrip.getArrivalTime() - toTargetTrip.getDepartureTime();
            newLabel.sequenceOfTrips.add(toTargetTrip);//this predecessor for start is start ID?
            newLabel.tripWithDriveInfos = toTargetTrip;
            return newLabel;
            }
        }


        // case 3: General case, add the trip after the last predecessor
        // judge whether the current trip can be extended to the parameter trip, which means the two legs can be connected
        // if it could extend, update the label
        // otherwise, it will return null;
        if (instance.getConnectionTime(this.tripWithDriveInfos.getIdOfTrip(), toTargetTrip.getIdOfTrip()) == Double.MAX_VALUE) {
            return null;
        }
        newLabel.cost = this.getCost() + instance.getIdleTimeCostForDriver(this.tripWithDriveInfos.getIdOfTrip(), toTargetTrip.getIdOfTrip());
        newLabel.totalWorkingTime = this.getTotalWorkingTime() + instance.getConnectionTime(this.tripWithDriveInfos.getIdOfTrip(), toTargetTrip.getIdOfTrip())
                + toTargetTrip.getArrivalTime() - toTargetTrip.getDepartureTime();

        newLabel.sequenceOfTrips = new ArrayList<>(this.sequenceOfTrips);//copy the history path
        newLabel.sequenceOfTrips.add(toTargetTrip);//add the trip to path
        newLabel.tripWithDriveInfos = toTargetTrip;
        return newLabel;
    }

    @Override
    public String toString() {
        String s = "Label{costForLeg = " + cost + "; totalWorkingTime = " + totalWorkingTime + ";\n";
        s += "\t predecessors = \n";
        for (int i = 0; i < this.sequenceOfTrips.size(); i++) {
            s += "\t " + sequenceOfTrips.get(i) + "\n";
        }
        s += "\t crewId=" + idOfDriver + ", startId=" + startIdOfDepot + ", endId=" + endId +
                '}';
        return s;
    }

    public static void main(String[] args) {
        //InstanceReader reader = new InstanceReader("instanceOfRoutingAndScheduling.txt");
        //InstanceReader reader = new InstanceReader("largerInstance.txt");
        InstanceReader reader = new InstanceReader("vehicleRoutingSmallExample.txt");
        Instance instance = reader.readFile();
        Label label0 = new Label(instance, 0);
        System.out.println("new:"+ label0);
//        System.out.println("label0 extend to leg6, add the leg6? " +label0.extend(instance.getLeg(6)));
//        System.out.println("label0 extend to leg0, null?"+label0.extend(instance.getLeg(0)));
        Label label1=label0.extend(instance.getExtendTrip(2));
        System.out.println(label1);
        Label label2=label1.extend(instance.getExtendTrip(4));
        System.out.println(label2);

//        System.out.println("label1 extend to leg5, add trip 6 and leg5? " +label1.extend(instance.getLeg(5)));
//        System.out.println("label1 extend to leg1, add trip 6 and leg1? " +label1.extend(instance.getLeg(1)));
//        Label label2=label1.extend(instance.getLeg(5));
//        System.out.println("label2 extend to leg4, add leg6, trip, and leg4? " +label2.extend(instance.getLeg(4)));
//        System.out.println("label0 extend to leg2, null? "+label0.extend(instance.getLeg(2)));
//        System.out.println("label0 extend to leg3, null? "+label0.extend(instance.getLeg(3)));
//        System.out.println("label0 extend to trip 6 then extend to leg1 and leg2 and null, whole path and EndId=13? " +label0.extend(instance.getLeg(6)).extend(instance.getLeg(1)).extend(instance.getLeg(2)).extend(null));
//



//        Label label5=label1.extend(instance.getLeg(0));
//        System.out.println(label5);
//        Label label2 = label1.extend(instance.getLeg(1));
//        //System.out.println( label2);
//        Label label3 = label2.extend(instance.getLeg(2));
//        // System.out.println( label3);
//        Label label4 = label3.extend(null);
//        System.out.println(label4);
//        System.out.println(label4.getLeg());
    }
}

