package Generator;


import Instance.Instance;
import Instance.InstanceReader;
import Instance.Trip;
import Instance.Depot;
import Solution.DriverSchedule;
import Instance.TripWithWorkingStatus;

import java.util.ArrayList;
import java.util.Collections;

public class PathGeneratorBasedOnGivenTripFromCurrentTripToSuccessor {
    private Instance instance;

    private double minReducedCost;

    public PathGeneratorBasedOnGivenTripFromCurrentTripToSuccessor(Instance instance) {
        this.instance = instance;
    }

    public ArrayList<DriverSchedule> generatePathsFromCurrentTripToSuccessor(Trip startingTrip) {
        //strep1: define a list contain all the feasible path starting from this given starting trip
        ArrayList<DriverSchedule> driverSchedules=new ArrayList<>();

        //Step2: sort trip according to the time and add this in to nodes
        ArrayList<Trip> allTrips=new ArrayList<>();
        for(int i=0;i<instance.getNbTrips();i++){
            allTrips.add(instance.getTrip(i));
        }
        Collections.sort(allTrips);
        //Step3: we put all the trips into nodes
        ArrayList<Node> nodes = new ArrayList<>();
        for(int i=0;i<instance.getNbTrips();i++){
            Node node = new Node(allTrips.get(i));
            nodes.add(node);
        }
        //Step4: initialize the labels, extend the label to  the current starting trip
        Label label = new Label(instance,startingTrip);
        for (Node node : nodes) {
            if (node.getTrip().equals(startingTrip)) {
                Label initLabel1 = label.extend(node.getTrip(), true);
                node.addLabel(initLabel1);
                Label initLabel2 = label.extend(node.getTrip(), false);
                node.addLabel(initLabel2);
            }
        }

        //Step5: extend the current label to the successor label
        for(int n=0;n<nodes.size();n++){
            Node currentNode=nodes.get(n);
            Trip currentTrip =currentNode.getTrip();
            for(int l=0;l< currentNode.getLabels().size();l++){// all the labels in current node// Q1: here I should add the condition, only for the un extended label of currentTrip
                Label labelI=currentNode.getLabels().get(l);
                for(int nn=0;nn<nodes.size();nn++){
                    Node successorNode=nodes.get(nn);
                    Trip successorTrip=successorNode.getTrip();
                    if(instance.getConnectionTime(currentTrip.getIdOfTrip(),successorTrip.getIdOfTrip())<=instance.getMaxPlanTime()){//Q2: If consider dominance rule it should also check whether
                        // it belongs to the untouchable trip of current trip
                        Label labelJ1= labelI.extend(successorTrip,true);
                        Label labelJ2=labelI.extend(successorTrip,false);
                        //Q3: here we check the dominance rule
                        successorNode.addLabel(labelJ1);
                        successorNode.addLabel(labelJ2);
                    }
                }
            }
        }
        //step6: extend all the label to null

        for (Node node : nodes) {
            for (Label labelToEnd : node.getLabels()) {
                if (labelToEnd != null) {
                    if ((labelToEnd.getTrip().getIdOfEndCity() == startingTrip.getIdOfStartCity())) {
                        Label finialLabel = labelToEnd.extend(null, false);
                        if (finialLabel != null && finialLabel.getEndId() != -1 && finialLabel.getTotalDrivingTime() > 0
                                && finialLabel.getTotalDrivingTime() <= instance.getMaxDrivingTime()
                                && finialLabel.getTotalWorkingTime() <= instance.getMaxWorkingTime()
                                && finialLabel.getTotalPathCost() < Double.MAX_VALUE) {
                            DriverSchedule driverSchedule = new DriverSchedule(instance);
                            for (int j = 0; j < finialLabel.getSequenceOfTripsWithWorkingStatus().size(); j++) {
                                int idOfStartCity = finialLabel.getSequenceOfTripsWithWorkingStatus().get(0).getIdOfStartCity();
                                for (int p = 0; p < instance.getNbDepots(); p++) {
                                    Depot depot = instance.getDepot(p);
                                    if (depot.getIdOfCityAsDepot() == idOfStartCity) {
                                        driverSchedule.setIdOfDepot(depot.getIdOfDepot());
                                        driverSchedule.setIndexDepotAsStartingPoint(depot.getIndexOfDepotAsStartingPoint());
                                        driverSchedule.setIndexDepotAsEndingPoint(depot.getIndexOfDepotAsEndingPoint());
                                    }
                                }
                                TripWithWorkingStatus tripWithWorkingStatus = finialLabel.getSequenceOfTripsWithWorkingStatus().get(j);
                                driverSchedule.addTripWithWorkingStatusInSchedule(tripWithWorkingStatus);
                            }
                            driverSchedules.add(driverSchedule);
                        }
                    }
                }

            }

        }
        return driverSchedules;
    }



    public ArrayList<DriverSchedule> generateMinReducedCostPathsFromCurrentTripToSuccessor(Trip startingTrip) {
        //strep1: define a list contain all the feasible path starting from this given starting trip
        ArrayList<DriverSchedule> driverSchedules=new ArrayList<>();

        //Step2: sort trip according to the time and add this in to nodes
        ArrayList<Trip> allTrips=new ArrayList<>();
        for(int i=0;i<instance.getNbTrips();i++){
            allTrips.add(instance.getTrip(i));
        }
        Collections.sort(allTrips);
        //Step3: we put all the trips into nodes
        ArrayList<Node> nodes = new ArrayList<>();
        for(int i=0;i<instance.getNbTrips();i++){
            Node node = new Node(allTrips.get(i));
            nodes.add(node);
        }
        //Step4: initialize the labels, extend the label to  the current starting trip
        Label label = new Label(instance,startingTrip);
        for (Node node : nodes) {
            if (node.getTrip().equals(startingTrip)) {
                Label initLabel1 = label.extend(node.getTrip(), true);
                node.addLabel(initLabel1);
                Label initLabel2 = label.extend(node.getTrip(), false);
                node.addLabel(initLabel2);
            }
        }

        //Step5: extend the current label to the successor label
        for(int n=0;n<nodes.size();n++){
            Node currentNode=nodes.get(n);
            Trip currentTrip =currentNode.getTrip();
            for(int l=0;l< currentNode.getLabels().size();l++){// all the labels in current node// Q1: here I should add the condition, only for the un extended label of currentTrip
                Label labelI=currentNode.getLabels().get(l);
                for(int nn=0;nn<nodes.size();nn++){
                    Node successorNode=nodes.get(nn);
                    Trip successorTrip=successorNode.getTrip();
                    if(instance.getConnectionTime(currentTrip.getIdOfTrip(),successorTrip.getIdOfTrip())<=instance.getMaxPlanTime()){//Q2: If consider dominance rule it should also check whether
                        // it belongs to the untouchable trip of current trip
                        Label labelJ1= labelI.extend(successorTrip,true);
                        Label labelJ2=labelI.extend(successorTrip,false);
                        //Q3: here we check the dominance rule
                        successorNode.addLabel(labelJ1);
                        successorNode.addLabel(labelJ2);
                    }
                }
            }
        }
        //step6: extend all the label to null

        for (Node node : nodes) {
            for (Label labelToEnd : node.getLabels()) {
                if (labelToEnd != null) {
                    double reducedCost=labelToEnd.getTotalReducedCostCost();
                    if (reducedCost<minReducedCost&&(labelToEnd.getTrip().getIdOfEndCity() == startingTrip.getIdOfStartCity())) {
                        Label finialLabel = labelToEnd.extend(null, false);
                        if (finialLabel != null && finialLabel.getEndId() != -1 && finialLabel.getTotalDrivingTime() > 0
                                && finialLabel.getTotalDrivingTime() <= instance.getMaxDrivingTime()
                                && finialLabel.getTotalWorkingTime() <= instance.getMaxWorkingTime()
                                && finialLabel.getTotalPathCost() < Double.MAX_VALUE) {
                            minReducedCost=reducedCost;
                            DriverSchedule driverSchedule = new DriverSchedule(instance);
                            for (int j = 0; j < finialLabel.getSequenceOfTripsWithWorkingStatus().size(); j++) {
                                int idOfStartCity = finialLabel.getSequenceOfTripsWithWorkingStatus().get(0).getIdOfStartCity();
                                for (int p = 0; p < instance.getNbDepots(); p++) {
                                    Depot depot = instance.getDepot(p);
                                    if (depot.getIdOfCityAsDepot() == idOfStartCity) {
                                        driverSchedule.setIdOfDepot(depot.getIdOfDepot());
                                        driverSchedule.setIndexDepotAsStartingPoint(depot.getIndexOfDepotAsStartingPoint());
                                        driverSchedule.setIndexDepotAsEndingPoint(depot.getIndexOfDepotAsEndingPoint());
                                    }
                                }
                                TripWithWorkingStatus tripWithWorkingStatus = finialLabel.getSequenceOfTripsWithWorkingStatus().get(j);
                                driverSchedule.addTripWithWorkingStatusInSchedule(tripWithWorkingStatus);
                            }
                            driverSchedules.add(driverSchedule);
                        }
                    }
                }

            }

        }
        return driverSchedules;
    }

    public double getMinReducedCost() {
        return minReducedCost;
    }


    @Override
    public String toString() {
        return "PathGeneratorBasedOnGivenTripFromCurrentTripToSuccessor{}";
    }



    public static void main(String[] args) {
        InstanceReader reader = new InstanceReader("inst_nbCity05_Size180_Day1_nbTrips020_combPer0.0.txt");//test vehicle example
        Instance instance = reader.readFile(); //this will  read the file
        //System.out.println(instance);
        System.out.println("this is my new code");
        PathGeneratorBasedOnGivenTripFromCurrentTripToSuccessor pathGeneratorBasedOnGivenTripFromCurrentTripToSuccessor = new PathGeneratorBasedOnGivenTripFromCurrentTripToSuccessor(instance);
        System.out.println("here is the new generating way: "+ pathGeneratorBasedOnGivenTripFromCurrentTripToSuccessor.generatePathsFromCurrentTripToSuccessor(instance.getTrip(1)));

    }


}
