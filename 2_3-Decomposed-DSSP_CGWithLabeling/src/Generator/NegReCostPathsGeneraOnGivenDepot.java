package Generator;

import ColumnGe.MasterProblem;
import Instance.Instance;
import Instance.InstanceReader;
import Instance.Trip;
import Instance.TripWithWorkingStatus;
import NewGraph.GraphRelatedToGivenDepot;
import NewGraph.Label;
import NewGraph.Node;
import NewGraph.NodeWithLabels;
import Solution.DriverSchedule;
import Solution.SchedulesReader;
import Solution.Solution;

import java.io.IOException;
import java.util.*;

/**
 * This class use labeling algorithm to generate the driver schedules go back to the given depot with  minimum-reduced cost
 */
public class NegReCostPathsGeneraOnGivenDepot {
    private GraphRelatedToGivenDepot graph;//including instance and given starting depot
    private MasterProblem masterProblem;
    private double minReducedCost;
    private int nbGeneLabelsWithGivenDepot;

    private double durOfDomInNanoSec;

    final double epsilon = 0.000001;

    final int maxNbSchedulesEachStaDepot=100;
    private int nbSchedulesWithMinReducedCost;

    public NegReCostPathsGeneraOnGivenDepot(GraphRelatedToGivenDepot graph, MasterProblem masterProblem) {
        this.graph = graph;
        this.masterProblem = masterProblem;
        this.minReducedCost = Double.MAX_VALUE; // Initialize to a large value;
        this.nbGeneLabelsWithGivenDepot = 0;
        this.durOfDomInNanoSec = 0;
        this.nbSchedulesWithMinReducedCost =0;
    }

    public ArrayList<DriverSchedule> generateMinReduCostScheOnGivenStDepot() {
        //Step1: define a list used for contains all the feasible paths
        ArrayList<DriverSchedule> driverSchedules = new ArrayList<>();

        //Step2: sort all the trips
        ArrayList<Trip> allTrips = new ArrayList<>();
        for (int i = 0; i < this.graph.getInstance().getNbTrips(); i++) {
            allTrips.add(this.graph.getInstance().getTrip(i));

        }
        Collections.sort(allTrips);

        //step3:   initialize the  nodeWithLabels list
        ArrayList<NodeWithLabels> listOfNodeWithLabels = new ArrayList<>();

        //step4:  initialize trip type node and its empty labels, put all of them into NodeWithLabels list
        for (int i = 0; i < this.graph.getInstance().getNbTrips(); i++) {
            Node node = new Node(this.graph.getInstance().getTrip(i));
            NodeWithLabels nodeWithLabels = new NodeWithLabels(node);
            listOfNodeWithLabels.add(nodeWithLabels);//add all the trip into the nodeWithLabels
        }

        //step5: initialize depot type node and its labels, put all of them into NodeWithLabels list
        // the starting depot and its one initialized label be put into the nodeWithLabels list
        // the ending depot  and its empty labels be put into nodeWithLabels list
        Node nodeAsStartingDepot = new Node(this.graph.getGivenDepot(), true);
        NodeWithLabels nodeWithLabels_StartingDepot = new NodeWithLabels(nodeAsStartingDepot);
        Label iniLabel = new Label(this.graph, masterProblem);

        nodeWithLabels_StartingDepot.addLabel(iniLabel);
        listOfNodeWithLabels.add(nodeWithLabels_StartingDepot);

        Node nodeAsEndingDepot = new Node(this.graph.getGivenDepot(), false);
        NodeWithLabels nodeWithLabelsAsEndingDepot = new NodeWithLabels(nodeAsEndingDepot);
        listOfNodeWithLabels.add(nodeWithLabelsAsEndingDepot);

        String startingDepotType = "startingDepot";
        String tripType = "trip";
        String endingDepotType = "endingDepot";
        int maxPlanTime = graph.getInstance().getMaxPlanTime();

        boolean termination = false;
        while (termination != true) {
            termination = true;
            for (int n = 0; n < listOfNodeWithLabels.size(); n++) {
                NodeWithLabels nodeWithLabelsI = listOfNodeWithLabels.get(n);
                if (!nodeWithLabelsI.getNewNode().getNodeType().equals(endingDepotType) && (nodeWithLabelsI.getLabels().size() != 0)) {//considering all the trips and startingDepot
                    LinkedList<Label> labels = nodeWithLabelsI.getLabels();
                    // Create ListIterator for the labels within nodeWithLabels
                    ListIterator<Label> labelIterator = labels.listIterator();
                    // Iterate through the labels using a ListIterator // for all the label of current nodeWithLabels I
                    while (labelIterator.hasNext()) {
                        Label labelOfI = labelIterator.next();
                        // Check if labelOfI is not null and has not been extended yet
                        if (labelOfI != null && (!labelOfI.getWhetherBeExtended())) {//Here we just choose those labels which are not be extended yet
                            for (int m = 0; m < listOfNodeWithLabels.size(); m++) {
                                NodeWithLabels nodeWithLabelsJ = listOfNodeWithLabels.get(m);// for all nodeWithLabels J
                                double connectionTime = graph.getConnectionTimeBetweenTwoNodesOnNewGraph(nodeWithLabelsI.getNewNode(), nodeWithLabelsJ.getNewNode());
                                if (connectionTime <= maxPlanTime && labelOfI.getTotalDrivingTime() <= graph.getInstance().getMaxDrivingTime()) {//only try to extend to the neighbour node
                                    int idOfFollowerNode = nodeWithLabelsJ.getNewNode().getId();
                                    // it could be a trip or the ending depot type, thus we need to separately extend
                                    if (nodeWithLabelsJ.getNewNode().getNodeType().equals(tripType) && (labelOfI.getUnreachableTripId().get(idOfFollowerNode)) == false) {//
                                        //Here is Situation 1: the neighbor is a reachable trip, then we extend to driving status and passenger status
                                        Label labelJ1 = labelOfI.extendTo(nodeWithLabelsJ.getNewNode(), 1);
                                        Label labelJ2 = labelOfI.extendTo(nodeWithLabelsJ.getNewNode(), 0);
                                        nbGeneLabelsWithGivenDepot = nbGeneLabelsWithGivenDepot + 2;
                                        //_______________________________ the following is for the labeling without dominance rule case
//                                            nodeWithLabelsJ.addLabel(labelJ1);
//                                            nodeWithLabelsJ.addLabel(labelJ2);
//                                            termination = false;// as long as there is an extension behaviour happened,
                                        // then we need to re-exam the current non-extension label in the whole nodeWithLabels of the graph
                                        // that means we need to do the for loop again, instead of just do once
                                        // ****************** Here is the labeling with dominance code case ***************************************************************************************************************************************
/**
 * Here is the dominance rule, we compare the current label J1 and label J2 with the existing label J
 * we only add the non-dominated label in the set
 * we remove the dominated label
 // ***/
                                        // returns the current value of the system timer, in nanoseconds
                                        double startTimeDom = System.nanoTime();
                                        // Check dominance of labelJ1 and labelJ2 against existing labels in nodeWithLabels J
                                        double reducedCostJ1 = labelJ1.getTotalReducedCostCost();
                                        double reducedCostJ2 = labelJ2.getTotalReducedCostCost();

                                        // Get the existing labels in nodeWithLabels J
                                        if (nodeWithLabelsJ.getLabels().isEmpty()) {
                                            /**
                                             * here is to ensure the label will be put in the list by the increasing reduced cost way
                                             * only the fist trip two label reduced costs are the same, we arrived in the other node, then it has history reduced cost
                                             *  but how to ensure if the reduced cost is the same, then we sort by other resources???????
                                             *  ????????????????????
                                             * */
                                            if (reducedCostJ1 < reducedCostJ2) {
                                                nodeWithLabelsJ.addLabel(labelJ1);
                                                nodeWithLabelsJ.addLabel(labelJ2);
                                            } else {
                                                nodeWithLabelsJ.addLabel(labelJ2);
                                                nodeWithLabelsJ.addLabel(labelJ1);
                                            }
                                            termination = false;

                                        } else {
                                            /**
                                             * Here is also need to pay attention, because  we check the dominance rule,
                                             * by the same time we add the dominated labels
                                             * */
                                            //there are some existing labels which need to try to compare the earlier labels
                                            //check the dominance before add the new label
                                            if (labelJ1.getTotalReducedCostCost() < labelJ2.getTotalReducedCostCost()) {
                                                boolean isLabelAdded1 = checkDomAddNonDomLabel(nodeWithLabelsJ, labelJ1);
                                                boolean isLabelAdded2 = checkDomAddNonDomLabel(nodeWithLabelsJ, labelJ2);
                                                if (isLabelAdded1 || isLabelAdded2) {
                                                    termination = false;
                                                }
                                            } else {
                                                boolean isLabelAdded2 = checkDomAddNonDomLabel(nodeWithLabelsJ, labelJ2);
                                                boolean isLabelAdded1 = checkDomAddNonDomLabel(nodeWithLabelsJ, labelJ1);
                                                if (isLabelAdded1 || isLabelAdded2) {
                                                    termination = false;
                                                }
                                            }
                                        }
                                        double endTimeDom = System.nanoTime();
                                        double durationOfCurrentDominance = endTimeDom - startTimeDom;
                                        durOfDomInNanoSec = durationOfCurrentDominance + durationOfCurrentDominance;
                                        //*****************************************************************************************************************************8
                                    } else if (nodeWithLabelsJ.getNewNode().getNodeType().equals(endingDepotType)) {
                                        // Here is Situation 2: the neighbor is ending depot, then we will extend to non-defined driving status
                                        Label labelJ = labelOfI.extendTo(nodeWithLabelsJ.getNewNode(), -1);
                                        nodeWithLabelsJ.addLabel(labelJ);
                                        //System.out.println("check nodeWithLabels" + nodeWithLabelsJ);
                                        termination = false;
                                    }

                                }
                            }
                        }
                        labelOfI.setWhetherBeExtended(true);
                    }
                }
            }
        }

        // below here is to generate the all the non-dominated reduced cost labels and put it in to the result ********************************
        List<Label> negativeReducedCostLabels = new ArrayList<>(); // Initialize an empty list  because there maybe more than one mini-Reduced cost labels
        // Comment1: before i use  Set<Label> minReducedCostLabels = new hashSet ();
        for (NodeWithLabels nodeWithLabels : listOfNodeWithLabels) {
            if (nodeWithLabels.getNewNode().getNodeType().equals(endingDepotType) && !nodeWithLabels.getLabels().isEmpty()) {

                for (int l = 0; l < nodeWithLabels.getLabels().size(); l++) {
                    Label label = nodeWithLabels.getLabels().get(l);

                    if (label != null && label.checkAtLeastOneIsDriving()
                            //here is to ensure the feasible path has at least one drip
                            && label.getTotalReducedCostCost() <=0) {
                        double negativeReducedCost = label.getTotalReducedCostCost();
                        negativeReducedCostLabels.add(label);// add the current min-reduced cost label
                    }
                }
                //System.out.println("negative Reduced cost labels"+ negativeReducedCostLabels);
            }

        }

        if (!negativeReducedCostLabels.isEmpty()) {
//**1 below
            // Sort minReducedCostLabels by reduced cost (most negative first)
            negativeReducedCostLabels.sort(Comparator.comparingDouble(Label::getTotalReducedCostCost));

//**1 up

            // 2 ** Get the first maxNbSchedulesEachStaDepot most negative labels
            List<Label> firstMaxNegativeLabels = negativeReducedCostLabels.subList(0, Math.min(maxNbSchedulesEachStaDepot, negativeReducedCostLabels.size()));
            minReducedCost=firstMaxNegativeLabels.get(0).getTotalReducedCostCost();

// 3   firstMaxNegativeLabels
            for (Label firstMaxNegReCostLabel: firstMaxNegativeLabels) {
                double reducedCost=firstMaxNegReCostLabel.getTotalReducedCostCost();
                System.out.println("reducedCost "+ reducedCost+"correspond label "+firstMaxNegReCostLabel);
                DriverSchedule driverSchedule = new DriverSchedule(this.graph.getInstance());
                driverSchedule.setIdOfDepot(this.graph.getGivenDepot().getIdOfDepot());
                driverSchedule.setIndexDepotAsStartingPoint(this.graph.getGivenDepot().getIndexOfDepotAsStartingPoint());
                driverSchedule.setIndexDepotAsEndingPoint(this.graph.getGivenDepot().getIndexOfDepotAsEndingPoint());

                for (TripWithWorkingStatus tripWithWorkingStatus : firstMaxNegReCostLabel.getSequenceOfTripsWithWorkingStatus()) {
                    driverSchedule.addTripWithWorkingStatusInSchedule(tripWithWorkingStatus);
                }
                driverSchedules.add(driverSchedule);
                nbSchedulesWithMinReducedCost++;
                System.out.println( "nb Schedules "+ nbSchedulesWithMinReducedCost);
                System.out.println(" the reduced cost is" +reducedCost);

            }
        }
        // up here is to generate the all the non-dominated reduced cost labels and put it in to the result ********************************
        System.out.println("For the given depot_" + graph.getGivenDepot().getIdOfDepot());
        System.out.println("The first "+maxNbSchedulesEachStaDepot+" negative reduced schedules are: " + driverSchedules);
        return driverSchedules;
    }

    private boolean checkDomAddNonDomLabel(NodeWithLabels nodeWithLabelsJ, Label newLabel) {
        double reducedCostOfNewLabel = newLabel.getTotalReducedCostCost();
        LinkedList<Label> existingLabelsInNodeJ = nodeWithLabelsJ.getLabels();
        // Create a ListIterator for the labels within nodeWithLabelsJ
        ListIterator<Label> existingLabelIterator = existingLabelsInNodeJ.listIterator();

        // Iterate through the labels in nodeWithLabelsJ using a ListIterator
        int counter = 0;

        while (existingLabelIterator.hasNext()) {
            Label labelJ = existingLabelIterator.next();
            double reducedCostJ = labelJ.getTotalReducedCostCost();
            if (reducedCostJ < reducedCostOfNewLabel) {
                if (isLabel_FDominatesLabel_S(labelJ, newLabel)) {
                    return  false;
                }
            } else if (reducedCostJ == reducedCostOfNewLabel) {
                if (isLabel_FDominatesLabel_S(labelJ, newLabel)) {
                    return false;
                }
                if (isLabel_FDominatesLabel_S(newLabel, labelJ)) {
                    // remove oldLabel J from the existingList
                    existingLabelIterator.remove();
                }
            } else {
                counter ++;
                if (counter == 1) {
                    /**
                     * here is to insert the new label and ensure it will be put by increasing reduced cost order*/
                    existingLabelIterator.previous();
                    // here we want to add the label before the current one to keep the list in the reduced cost increasing order,
                    // so we first change the adverse iteration direction, by using previous() to put the current label with smaller reduced cost
                    existingLabelIterator.add(newLabel);// then add the elements
                    existingLabelIterator.next();// then change back to the direction next() to move forward,
                }

                if (isLabel_FDominatesLabel_S(newLabel, labelJ)) {
                    existingLabelIterator.remove();
                }
            }
        }
        if (counter == 0) { //if all the while loop run, and there the new label never comes to the third part compare
                            // and never be dominated in the first two steps, so we need to add this non-dominated label
            existingLabelsInNodeJ.add(newLabel);
        }
        return true;
    }


    private boolean isLabel_FDominatesLabel_S(Label labelF, Label labelS) {
        boolean isLabel_FDominatesLabel_S = false;
        //Comment:  boolean type check at least one driving, when we check we need check each element  of the list
        boolean atLeastOneIsDrivingLabelF=labelF.checkAtLeastOneIsDriving();
        boolean atLeastOneIsDrivingLabelS=labelS.checkAtLeastOneIsDriving();
        if ( atLeastOneIsDrivingLabelF && atLeastOneIsDrivingLabelS) {
            if (labelF.checkWhetherDrivingStatusIsSame(labelS)) {
                if (labelF.whetherThisDominatesUnderSameDrivingStatus(labelS)) {
                    //Dominance 1
                    isLabel_FDominatesLabel_S = true;
                }
            } else {
                if (labelF.whetherThisDominatesUnderDifferentDrivingStatus(labelS)) {
                    //Dominance 2
                    isLabel_FDominatesLabel_S = true;
                }
            }
        } else if ((!atLeastOneIsDrivingLabelF) && (!atLeastOneIsDrivingLabelS)) {
            //Dominance 1
            if (labelF.whetherThisDominatesUnderSameDrivingStatus(labelS)) {
                isLabel_FDominatesLabel_S = true;
            }
        }
        return isLabel_FDominatesLabel_S;
    }


    public double getMinReducedCost() {
        return minReducedCost;
    }

    public int getNbLabelsOnGivenDepot() {
        return nbGeneLabelsWithGivenDepot;
    }

    public double getDurOfDomInNanoSec() {
        return durOfDomInNanoSec;
    }

    public int getNbSchWithMinReduCost() {
        return nbSchedulesWithMinReducedCost;
    }

    @Override
    public String toString() {
        return "MinReCostPathsGeneraOnGivenDepot{" +
                '}';
    }

    public static void main(String[] args) throws IOException {
        InstanceReader reader = new InstanceReader("inst_nbCity05_Size180_Day1_nbTrips020_combPer0.0.txt");//test vehicle example
        Instance instance = reader.readFile(); //this will  read the file
        System.out.println(instance);

        SchedulesReader schedulesReader = new SchedulesReader("feaSol_nbCity05_Size180_Day1_nbTrips020_combPer0.0.txt", instance);
        Solution initialSchedules = schedulesReader.readFile();
        System.out.println(initialSchedules);
        System.out.println("initialColumns: " + initialSchedules.getDriverSchedules().size());

        MasterProblem masterProblem = new MasterProblem(instance, initialSchedules);
        masterProblem.solveRMPWithCplex();//这一步仅仅是看RMP的求解情况

        GraphRelatedToGivenDepot graphRelatedToGivenDepot1 = new GraphRelatedToGivenDepot(instance, instance.getDepot(1));

        NegReCostPathsGeneraOnGivenDepot pathsGeneraOnGivenDepot = new NegReCostPathsGeneraOnGivenDepot(graphRelatedToGivenDepot1, masterProblem);
        System.out.println("schedule: " + pathsGeneraOnGivenDepot.generateMinReduCostScheOnGivenStDepot());
        System.out.println("reduced cost 1: " + pathsGeneraOnGivenDepot.getMinReducedCost());
        System.out.println("reduced cost 2:" + pathsGeneraOnGivenDepot.minReducedCost);
    }
}
