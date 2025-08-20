package NewGraph;

import NewGraph.Node;
import Instance.Depot;
import Instance.Instance;
import Instance.InstanceReader;
import ShortestTimeCalculate.CalculatorRelatedToGivenDepot;

/**
 * this class is in order to build a graph, which nodes are including the all the trips and a given depot
 * the weight of arc should not be zero or infinite, thus here it uses a specific small value and large value
 * * (in order to use Dijkstra algorithm solve how much is the shortest time for each trip go back to a given depot)
 */

public class GraphRelatedToGivenDepot {
    private Instance instance;
    private Depot givenDepot;
    final double smallValue = 0.0000001;
    final double largeValue = 9999999;
//    private CalculatorRelatedToGivenDepot calc;

    public GraphRelatedToGivenDepot(Instance instance, Depot givenDepot) {
        this.instance = instance;
        this.givenDepot = givenDepot;
//        this.calc = new CalculatorRelatedToGivenDepot(this);
    }

    public Instance getInstance() {
        return instance;
    }

    public Depot getGivenDepot() {
        return givenDepot;
    }

    public double getConnectionTimeBetweenTwoNodesOnNewGraph(Node node1, Node node2) {
        String startingDepotType = "startingDepot";
        String tripType = "trip";
        String endingDepotType = "endingDepot";

        double connectionTime = largeValue;
        if (node1.getNodeType() == tripType && node2.getNodeType() == tripType) {

            if (instance.getConnectionTimeAfterClearNonValidArc(node1.getId(), node2.getId()) <= instance.getMaxPlanTime()) {
                connectionTime = instance.getConnectionTimeAfterClearNonValidArc(node1.getId(), node2.getId());
            }

        } else if (node1.getNodeType() == tripType && node2.getNodeType() == endingDepotType) {
            int idTrip = node1.getId();
            int idDepot = node2.getId();
            if (idDepot == givenDepot.getIdOfDepot()) {
                if (instance.getTrip(idTrip).getIdOfEndCity() == instance.getDepot(idDepot).getIdOfCityAsDepot()) {
                    connectionTime = smallValue;
                }
            }
        } else if (node2.getNodeType() == tripType && node1.getNodeType() == startingDepotType) {
            int idTrip = node2.getId();
            int idDepot = node1.getId();
            if (idDepot == givenDepot.getIdOfDepot()) {
                if (instance.getTrip(idTrip).getIdOfStartCity() == instance.getDepot(idDepot).getIdOfCityAsDepot()) {
                    connectionTime = 0;
                }
            }

        }
        return connectionTime;
    }

//    public CalculatorRelatedToGivenDepot getCalculatorRelated() {
//        return this.calc;
//    }

    @Override
    public String toString() {
        return "GraphRelatedToGivenDepot{" + "\n" +
                "\t" + "Here is the instance: " + instance + " ; " + "\n" +
                "\t" + "Here is the givenDepot: " + givenDepot + "\n" +
                '}';
    }

    public static void main(String[] args) {
        InstanceReader reader = new InstanceReader("inst_nbCity05_Size180_Day1_nbTrips020_combPer0.0.txt");
        Instance instance = reader.readFile();
        System.out.println(instance);

        Node node1 = new Node(instance.getDepot(0), true);
        Node node2 = new Node(instance.getTrip(1));
        Node node3 = new Node(instance.getDepot(1), false);
        System.out.println(node1);
        System.out.println(node2);
        System.out.println(node3);
        GraphRelatedToGivenDepot graphRelatedToGivenDepot = new GraphRelatedToGivenDepot(instance, instance.getDepot(0));
        System.out.println("graphRelatedToGivenDepot is " + graphRelatedToGivenDepot);
        System.out.println(graphRelatedToGivenDepot.getConnectionTimeBetweenTwoNodesOnNewGraph(node1, node3));
    }









}
