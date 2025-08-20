package PathsForDrivers;

import Instance.Instance;
import Instance.InstanceReader;
import Solution.TripWithDriveInfos;
import Solution.PathForDriver;

import java.util.ArrayList;
import java.util.Collections;

import static java.util.Collections.sort;

/**
 * Note: there is more than one path for driver to go from a designed depot to another depot
 * Here we want to construct a method that give any idOfDriver, then we can return all feasible paths for driver.
 * We obtain the paths from the labels which contain the sequence of trips, and the cost of "driverPath-----actually it is just sequence of trips in that class", the total working time in the path
 */
public class PathGenerator {
    private Instance instance;

    public PathGenerator(Instance instance) {
        this.instance = instance;
    } //Construct a default pathGenerator

    public ArrayList<PathForDriver> generatePathForDriver(int idOfDriver) {
        // First, we define a list which used for contains all feasible paths of this specific driver
        ArrayList<PathForDriver> pathsForDriver = new ArrayList<>();

        // Second, we sort all Trips;
        // Because instance.getTrips() will return Trips[]; in order to use Collection.sort,  put trips into Arraylist<Trip>()；
        ArrayList<TripWithDriveInfos> allTripWithDriveInfos = new ArrayList<>();
        for (int i = 0; i < instance.getNbTrips(); i++) {
            allTripWithDriveInfos.add(instance.getExtendTrip(i));
        }
        /**
         * here in order to use the sort, we need to define how to compare in the "Trip" class;
         * it needs @Override public int compareTo(Trip trip)  in the "Trip" class;
         * it needs @Override public boolean equals(Object o) in the "Trip" class;
         * and @Override public int hashCode() in the "Trip" class;
         * and the after "public class Trip" need to + "implements Comparable<Trip>" then it will work
         * */
        Collections.sort(allTripWithDriveInfos);

        // Third, we put all the trips  into nodes
        ArrayList<Node> nodes = new ArrayList<>();
        for (int i = 0; i < instance.getNbTrips(); i++) {
            Node node = new Node(idOfDriver, allTripWithDriveInfos.get(i));
            nodes.add(node);
        }

        // Fourth, for this specific idDriver, extend the empty label to all the legs of nodes, then get the initialized nodes
        Label label = new Label(instance, idOfDriver);
        for (Node node : nodes) {
            Label initiLabel = label.extend(node.getExtendTrip());
            node.addLabel(initiLabel); //Don't forget obtain the result label add to the current node
        }


        // Fifth, (deal with middle node) extend all the labels() of the previous nodes() to the current node

        for (int i = 0; i < nodes.size(); i++) { // for any (current) node
            for (int j = 0; j < i; j++) { // for all nodes before this current node
                for (int k = 0; k < nodes.get(j).getLabels().size(); k++) {//for all labels of the specific previous node
                    Label previousLabel = nodes.get(j).getLabels().get(k);//for one label of the specific previous node
                    Label newLabelOfMiddle = previousLabel.extend(nodes.get(i).getExtendTrip());
                    nodes.get(i).addLabel(newLabelOfMiddle);
                }
            }
        }

        //Finally, (deal with end) extend all the labels() to the EndOfCrew
        for (Node node : nodes) {
            for (Label labelToEnd : node.getLabels()) {
                Label finalLabel = labelToEnd.extend(null);
                if (finalLabel != null && finalLabel.getCost() != Double.MAX_VALUE) {
                    System.out.println(finalLabel);
                    //Third, we need judge if this node is the end for crew?
                    // if there are feasible path for crew How to get all labels of this node? Add the legs to the path of Driver?
                    PathForDriver pathForDriver = new PathForDriver(instance, idOfDriver);//and the paths are made up by pathForDriver Attention: it need change according to
                    for (int j = 0; j < finalLabel.getSequenceOfTrips().size(); j++) {
                        pathForDriver.addTripInDriverPath(finalLabel.getSequenceOfTrips().get(j));
                    }
                    pathsForDriver.add(pathForDriver);
                }
            }

        }
        return pathsForDriver;
    }


    @Override
    public String toString() {
        return "PathGenerator{" +
                "instance=" + instance +
                '}';
    }

    public static void main(String[] args) {
        //InstanceReader reader = new InstanceReader("instanceOfRoutingAndScheduling.txt");
        //InstanceReader reader = new InstanceReader("largerInstance.txt");
        InstanceReader reader = new InstanceReader("vehicleRoutingSmallExample.txt");//假如换新文件了，记得下面需要给出人的路径也要修改，每个例子中的人数又不一样
        Instance instance = reader.readFile(); //这个语句将文本的内容就读出来了
        PathGenerator pathGenerator = new PathGenerator(instance);
        pathGenerator.generatePathForDriver(0);
        pathGenerator.generatePathForDriver(1);
        pathGenerator.generatePathForDriver(2);
        pathGenerator.generatePathForDriver(3);
        pathGenerator.generatePathForDriver(4);
        pathGenerator.generatePathForDriver(5);
        pathGenerator.generatePathForDriver(6);
        // pathGenerator.generatePathForCrew(7);
//        System.out.println(pathGenerator.generatePathForCrew(0));
//        System.out.println(pathGenerator.generatePathForCrew(1));
//        System.out.println(pathGenerator.generatePathForCrew(2));
//        System.out.println(pathGenerator.generatePathForCrew(3));
//        System.out.println(pathGenerator.generatePathForCrew(4));
//        System.out.println(pathGenerator.generatePathForCrew(5));
//        System.out.println(pathGenerator.generatePathForCrew(6));
//        System.out.println(pathGenerator.generatePathForCrew(7));
    }

}



