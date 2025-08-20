package PathsForDrivers;

import Instance.Instance;
import Instance.InstanceReader;
import Solution.TripWithDriveInfos;

import java.util.ArrayList;

/**
 * This class can be seen as a "generalized one" class or extend of the class of "trip" class: adding a or several labels to the node,
 * in order to give the order to the node.
 * if for any node only has one label, then we can see it as "trip" class
 */

public class Node {
    private int idOfCrew;
    private TripWithDriveInfos tripWithDriveInfos;
    private ArrayList<Label> labels;

    public Node(int idOfCrew, TripWithDriveInfos tripWithDriveInfos) {
        this.idOfCrew = idOfCrew;
        this.tripWithDriveInfos = tripWithDriveInfos;
        this.labels = new ArrayList<>();
    }

    public void addLabel(Label label) {
        if (label != null) {
            this.labels.add(label);
        }
    }


    public TripWithDriveInfos getExtendTrip() {
        return tripWithDriveInfos;
    }

    public ArrayList<Label> getLabels() {
        return labels;
    }

    @Override
    public String toString() {
        return "Node{" +
                "trip=" + tripWithDriveInfos +
                ", labels=" + labels +
                '}';
    }

    public static void main(String[] args) {
        //InstanceReader reader = new InstanceReader("instanceOfRoutingAndScheduling.txt");
        //InstanceReader reader = new InstanceReader("largerInstance.txt");
        InstanceReader reader = new InstanceReader("vehicleRoutingSmallExample.txt");
        Instance instance = reader.readFile();
        Label label0 = new Label(instance, 0);
        //System.out.println(   label0);
        Label label1 = label0.extend(instance.getExtendTrip(6));
        //System.out.println(  label1);
        Label label2 = label1.extend(instance.getExtendTrip(1));
        //System.out.println( label2);
        Label label3 = label2.extend(instance.getExtendTrip(2));
        // System.out.println( label3);
        Label label4 = label3.extend(null);

        Node node0 = new Node(0, instance.getExtendTrip(6));
        System.out.println("leg6 with label = null?" +node0);
        node0.labels.add(label0);
        System.out.println("node0 add label 0"+node0);
        node0.labels.add(label1);
        // System.out.println(node0);
        node0.labels.add(label2);
        //System.out.println(node0);
        node0.labels.add(label3);
        // System.out.println(node0);
        node0.labels.add(label4);
        // System.out.println(node0);

    }

}

