
package ColumnGe;


import Solution.DriverSchedule;
import Solution.SchedulesReader;
import Solution.Solution;
import ilog.concert.*;
import ilog.cplex.IloCplex;
import Instance.Instance;
import Instance.*;

import java.io.IOException;
import java.util.ArrayList;

public class SubProblemSolvedByCplex {
    private Instance instance;
    private double[] dualSolutionOfRMPConstraintNbDriver;//lameda
    private double[] dualSolutionOfRMPConstraintOneDriverDriving;//beta
    private double[] dualSolutionOfRMPConstraintShortConnectionOut;//xi
    private double[] dualSolutionOfRMPConstraintShortConnectionIn;//eta
    private double[][] dualSolutionOfRMPConstraintLinkShortConnection;//zeta
    private double dualSolutionOfRMPConstraintNbAvailableDriver;//gamma
    private MasterProblem masterProblem;
    private IloCplex cplex;
    private IloNumVar varSourceDepot[];
    private IloNumVar varDepotSink[];
    private IloNumVar varDriverArc[][];
    private IloNumVar varDrivingStatusTrip[];
    private IloNumVar varChangeOver[][];


    public SubProblemSolvedByCplex(Instance instance, MasterProblem masterProblem) {
        this.instance = instance;
        this.masterProblem = masterProblem;
    }

    public void initializeModelForSubProblem() throws IloException {
        this.cplex = new IloCplex();
        defineDecisionVariables();
        defineObjectiveFunction();// here should be modified only define the initial objective function
        cnstSameStartingAndEndingDepot();
        cnstFlowOfStartingDepot();
        cnstFlowOfEndingDepot();
        cnstFlowForEachTrip();
        cnstMaxDrivingTime();
        cnstMaxWorkingTime();
        cnstLinkDrivingStatusAndDriveArc();
        cnstChangeOver1();
        cnstChangeOver2();
        cnstOneDepotIsUsed();
        cnstAtLeastOneTripIsDrivingStatus();
    }

    public double getReducedCostOfSubProblemFromCplex() throws IloException {
       //here we don't use getObjectiveValues
        if(cplex.getStatus().equals(IloCplex.Status.Optimal)){
            return this.cplex.getObjValue();

        }else {
            return this.cplex.getBestObjValue();
        }
    }

    // write the objective function will iterate each time  and use this.cplex.getObjective.setExpr(obj);

    public DriverSchedule solveSubProblemWithCplex() throws IloException {
        try {
            setObjectiveFunctionAccordingToMasterProblem();
            cplex.exportModel("subProblemOfDriverSchedule.lp");

            //solve
            this.cplex.setParam(IloCplex.Param.Threads, 1);

            if(cplex.getNMIPStarts()>0){
                cplex.deleteMIPStarts(0,cplex.getNMIPStarts());
            }
            //here is to avoid mip start, which will influence my result

            boolean solve = this.cplex.solve();
            System.out.println(solve);
            //print
            System.out.println("subProblem solving status: " +cplex.getStatus());
            System.out.println("SubProblem solved by Cplex obj (objective) = " + cplex.getObjValue());// print out the subProblem objective values
            System.out.println("subProblem solved by Cplex best obj= " + cplex.getBestObjValue());
            if(cplex.getObjValue() < cplex.getBestObjValue() - 1) {
                System.out.println("Here is something wrong, we need to compare the reduced cost with labeling to depend on which one to use.");
               // System.exit(0);
            }
            printOutSolution();// print the variables values
            cplex.close();
            cplex.end();

        } catch (IloException e) {
            e.printStackTrace();
            System.exit(-1);
        }
        return getOneBestDriverSchedule();

    }

    private void setObjectiveFunctionAccordingToMasterProblem() throws IloException {
        // get the dual solution from the master problem, (this part must be done after solving the master problem)
        this.dualSolutionOfRMPConstraintNbDriver = this.masterProblem.getDualFromConstraintNbDriver();//lameda
        this.dualSolutionOfRMPConstraintOneDriverDriving = this.masterProblem.getDualFromConstraintOneDriving();//beta
        //remove shortConnection 4 in the subProblem(following 3 lines)
        this.dualSolutionOfRMPConstraintShortConnectionOut = this.masterProblem.getDualFromConstraintShortConnectionOut();//xi
        this.dualSolutionOfRMPConstraintShortConnectionIn = this.masterProblem.getDualFromConstraintShortConnectionIn();//eta
        this.dualSolutionOfRMPConstraintLinkShortConnection = this.masterProblem.getDualFromConstraintLinkShortConnection();//zeta
        this.dualSolutionOfRMPConstraintNbAvailableDriver = this.masterProblem.getDualFromConstraintAvailableDriver();//gamma

        double fixedValueInObjective = instance.getFixedCostForDriver() - this.dualSolutionOfRMPConstraintNbAvailableDriver;
        IloLinearNumExpr obj = cplex.linearNumExpr();
        obj.setConstant(fixedValueInObjective);//add the constant to the objective
        // System.out.println("check subProblem fixed " + obj);

        for (int i = 0; i < this.instance.getNbTrips(); i++) {
            for (int j = 0; j < this.instance.getNbTrips(); j++) {
                if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {
                    obj.addTerm(instance.getIdleTimeCostForDriver(i, j), this.varDriverArc[i][j]);//idle time cost
                }
            }
        }
        for (int i = 0; i < this.instance.getNbTrips(); i++) {
            for (int j = 0; j < this.instance.getNbTrips(); j++) {
                if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {
                    obj.addTerm(instance.getCostForChangeOver(), this.varChangeOver[i][j]);// changeoverCost
                }
            }
        }

        //\sum\sum -\lameda * x_i_j
        for (int i = 0; i < instance.getNbTrips(); i++) {
            if (instance.whetherDriverCanEndAtTrip(i)) {
                int idOfCityEnding = instance.getTrip(i).getIdOfEndCity();
                for (int p = 0; p < instance.getNbDepots(); p++) {
                    Depot depot = instance.getDepot(p);
                    if (depot.getIdOfCityAsDepot() == idOfCityEnding) {
                        obj.addTerm(-this.dualSolutionOfRMPConstraintNbDriver[i], varDriverArc[i][depot.getIndexOfDepotAsEndingPoint()]);
                    }
                }
            }

            for (int j = 0; j < instance.getNbTrips(); j++) {
                if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {
                    obj.addTerm(-this.dualSolutionOfRMPConstraintNbDriver[i], varDriverArc[i][j]);
                }
            }
        }
        //\sum\sum -\beta * x_i
        for (int i = 0; i < instance.getNbTrips(); i++) {
            obj.addTerm(-this.dualSolutionOfRMPConstraintOneDriverDriving[i], varDrivingStatusTrip[i]);
        }

        //-\sum\sum shortConnection * \zeta_ij
        for (int i = 0; i < this.instance.getNbTrips(); i++) {
            for (int j = 0; j < this.instance.getNbTrips(); j++) {
                if (instance.getConnectionTimeAfterClearNonValidArc(i, j) == instance.getShortConnectionTimeForDriver()) {
                    obj.addTerm(-this.dualSolutionOfRMPConstraintLinkShortConnection[i][j], varDriverArc[i][j]);
                }
            }
        }
        // solve set
        this.cplex.getObjective().setExpr(obj);
    }

    private DriverSchedule getOneBestDriverSchedule() throws IloException {
        // here is try to build a new DriverSchedule according to this subProblem
        DriverSchedule driverScheduleFromSubP = new DriverSchedule(this.instance);
        //find the first trip
        int idOfFirstTrip = -1;
        for (int i = 0; i < instance.getNbTrips(); i++) {
            boolean whetherDriving = false;
            if (instance.whetherDriverCanStartWithTrip(i)) {
                for (int p = 0; p < instance.getNbDepots(); p++) {
                    int idCityAsDepot = instance.getDepot(p).getIdOfCityAsDepot();
                    int idOfStartingCityOfTrip = instance.getTrip(i).getIdOfStartCity();
                    if (idCityAsDepot == idOfStartingCityOfTrip) {
                        int idOfIndexAsStarting = instance.getDepot(p).getIndexOfDepotAsStartingPoint();
                        int idOfIndexAsEnding = instance.getDepot(p).getIndexOfDepotAsEndingPoint();
                        if (cplex.getValue(this.varDriverArc[idOfIndexAsStarting][i]) > 0.99) {
                            //System.out.println("check first trip " + i + " value " + cplex.getValue(this.varDriverArc[idOfIndexAsStarting][i]));
                            driverScheduleFromSubP.setIdOfDepot(p);
                            driverScheduleFromSubP.setIndexDepotAsStartingPoint(idOfIndexAsStarting);
                            driverScheduleFromSubP.setIndexDepotAsEndingPoint(idOfIndexAsEnding);
                            idOfFirstTrip = i;
                            Trip firstTrip = instance.getTrip(i);
                            if (cplex.getValue(this.varDrivingStatusTrip[i]) > 0.99) {
                                whetherDriving = true;
                            }
                            TripWithWorkingStatus tripWithWorkingStatus = new TripWithWorkingStatus(firstTrip, whetherDriving);
                            driverScheduleFromSubP.addTripWithWorkingStatusInSchedule(tripWithWorkingStatus);
                            break;
                        }

                    }

                }
            }
        }
        //now find the next trip
        int idOfCurrentTrip = idOfFirstTrip;
        //for(int j=0;j<instance.getNbTrips();j++){
        boolean findNextTrip = true;
        while (findNextTrip) {
            findNextTrip = false;
            for (int j = 0; j < instance.getNbTrips(); j++) {
                boolean whetherDrive = false;
                //System.out.println("check " + idOfCurrentTrip + " " + j);
                //System.out.println(instance.getConnectionTime(idOfCurrentTrip, j) <= instance.getMaxPlanTime());
                if (instance.getConnectionTimeAfterClearNonValidArc(idOfCurrentTrip, j) <= instance.getMaxPlanTime()) {
                    if (cplex.getValue(this.varDriverArc[idOfCurrentTrip][j]) > 0.9999) {
                        //System.out.println("check subProblem arc " + idOfCurrentTrip + " " + j);
                        Trip trip = instance.getTrip(j);
                        if (cplex.getValue(this.varDrivingStatusTrip[j]) > 0.9999) {
                            whetherDrive = true;
                        }
                        TripWithWorkingStatus tripWithWorkingStatus = new TripWithWorkingStatus(trip, whetherDrive);
                        driverScheduleFromSubP.addTripWithWorkingStatusInSchedule(tripWithWorkingStatus);
                        idOfCurrentTrip = j;
                        findNextTrip = true;

                    }

                }
            }
        }
        System.out.println("best schedule solved from subProblem: " + driverScheduleFromSubP);
        return driverScheduleFromSubP;
    }

    private void printOutSolution() throws IloException {
        for (int p = 0; p < instance.getNbDepots(); p++) {
            if (cplex.getValue(this.varSourceDepot[p]) >0.99) {
                // System.out.println("check subProblem source depot" + p);
            }
            if (cplex.getValue(this.varDepotSink[p]) >0.99) {
                // System.out.println("check supProblem depot sink" + p);
            }
        }

        for (int i = 0; i < instance.getNbTrips(); i++) {
            if (cplex.getValue(this.varDrivingStatusTrip[i]) >0.99) {
//                 System.out.println("driving status in trip "+i +" value:  "+ cplex.getValue(this.varDrivingStatusTrip[i]));
            }

        }
//        System.out.println("trip 19: "+cplex.getValue(this.varDrivingStatusTrip[19]));

        for (int i = 0; i < instance.getNbTrips(); i++) {
            if (instance.whetherDriverCanStartWithTrip(i)) {
                Trip startingTrip = instance.getTrip(i);
                for (int p = 0; p < instance.getNbDepots(); p++) {
                    Depot depot = instance.getDepot(p);
                    int indexOfStartingDepot = depot.getIndexOfDepotAsStartingPoint();
                    if (depot.getIdOfCityAsDepot() == startingTrip.getIdOfStartCity()) {
                        if (cplex.getValue(this.varDriverArc[indexOfStartingDepot][i]) > 0.999) {
                            //System.out.println("check subProblem source index depot_"+depot.getIdOfDepot()+" trip_ " + i +"value of varDrivingArc "+cplex.getValue(this.varDriverArc[indexOfStartingDepot][i]) );
                        }
                    }
                }
            }

            if (instance.whetherDriverCanEndAtTrip(i)) {
                Trip endingTrip = instance.getTrip(i);
                for (int p = 0; p < instance.getNbDepots(); p++) {
                    Depot depot = instance.getDepot(p);
                    int indexOfEndingDepot = depot.getIndexOfDepotAsEndingPoint();
                    if (depot.getIdOfCityAsDepot() == endingTrip.getIdOfEndCity()) {
                        if (cplex.getValue(this.varDriverArc[i][indexOfEndingDepot]) > 0.999) {
                            // System.out.println("check subProblem trip_"+i+"sink_"+depot.getIdOfDepot()+"value of varDrivingArc" +cplex.getValue(this.varDriverArc[i][indexOfEndingDepot]));
                        }
                    }
                }
            }
            for (int j = 0; j < instance.getNbTrips(); j++) {
                if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= this.instance.getMaxPlanTime()) {
                    if (cplex.getValue(this.varDriverArc[i][j]) > 0.999) {
                        // System.out.println("check arc trip_" + i + "_" + j + " = " + cplex.getValue(this.varDriverArc[i][j]));
                    }
                }
            }
        }
    }

    private void cnstAtLeastOneTripIsDrivingStatus() throws IloException {
        //add constraint at least one trip the driver should be in driving status
        IloLinearNumExpr exprOneDriving = cplex.linearNumExpr();
        for (int i = 0; i < instance.getNbTrips(); i++) {
            exprOneDriving.addTerm(this.varDrivingStatusTrip[i], 1);
        }
        IloRange constraintForAtLestOneTripShouldInDrivingStatus = cplex.addGe(exprOneDriving, 1, "totalNbDrivingTrip");
    }
    private void cnstOneDepotIsUsed() throws IloException {
        // add constraint only one depot is used on the solution
        IloLinearNumExpr exprNbDepot = cplex.linearNumExpr();
        for (int p = 0; p < instance.getNbDepots(); p++) {
            exprNbDepot.addTerm(this.varSourceDepot[p], 1);
        }
        IloRange constraintForTotalNbDepot = cplex.addEq(exprNbDepot, 1, "totalNbDepot");
    }
    private void cnstChangeOver2() throws IloException {
        //constraint changeover2
        for (int i = 0; i < instance.getNbTrips(); i++) {
            for (int j = 0; j < instance.getNbTrips(); j++) {
                if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <=this.instance.getMaxPlanTime()) {
                    IloLinearNumExpr exprChangeOver2 = cplex.linearNumExpr();
                    exprChangeOver2.addTerm(this.varDriverArc[i][j], 1);
                    exprChangeOver2.addTerm(this.varDrivingStatusTrip[j], 1);
                    exprChangeOver2.addTerm(this.varDrivingStatusTrip[i], -1);
                    exprChangeOver2.addTerm(this.varChangeOver[i][j], -1);
                    IloRange constraintForChangeOver = cplex.addLe(exprChangeOver2, 1, "changeover2" + i + j);
                }
            }
        }
    }
    private void cnstChangeOver1() throws IloException {
        //constraint changeover1
        for (int i = 0; i < instance.getNbTrips(); i++) {
            for (int j = 0; j < instance.getNbTrips(); j++) {
                if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <=this.instance.getMaxPlanTime()) {
                    IloLinearNumExpr exprChangeOver1 = cplex.linearNumExpr();
                    exprChangeOver1.addTerm(this.varDriverArc[i][j], 1);
                    exprChangeOver1.addTerm(this.varDrivingStatusTrip[i], 1);
                    exprChangeOver1.addTerm(this.varDrivingStatusTrip[j], -1);
                    exprChangeOver1.addTerm(this.varChangeOver[i][j], -1);
                    IloRange constraintForChangeOver = cplex.addLe(exprChangeOver1, 1, "changeover1 Trip" + i + j);
                }
            }
        }
    }
    private void cnstLinkDrivingStatusAndDriveArc() throws IloException {
        //  linking constraint driving status and drive arc
        for (int i = 0; i < instance.getNbTrips(); i++) {
            IloLinearNumExpr exprDriving = cplex.linearNumExpr();
            exprDriving.addTerm(this.varDrivingStatusTrip[i], 1);

            IloLinearNumExpr exprDriveArc = cplex.linearNumExpr();

            //end at trip i
            if (instance.whetherDriverCanEndAtTrip(i)) {
                for (int k = 0; k < instance.getNbDepots(); k++) {
                    Depot depot = instance.getDepot(k);
                    if (depot.getIdOfCityAsDepot() == instance.getTrip(i).getIdOfEndCity()) {
                        exprDriveArc.addTerm(this.varDriverArc[i][depot.getIndexOfDepotAsEndingPoint()], 1);
                    }
                }
            }
            //normal case
            for (int j = 0; j < instance.getNbTrips(); j++) {
                if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <=this.instance.getMaxPlanTime()) {
                    exprDriveArc.addTerm(this.varDriverArc[i][j], 1);
                }
            }
            IloConstraint constraintLink = cplex.addLe(exprDriving, exprDriveArc, "DrivingAndArcFor trip" + i);
        }
    }
    private void cnstMaxWorkingTime() throws IloException {
        //maxWorking
        IloLinearNumExpr exprWorkingTime = cplex.linearNumExpr();
        for (int i = 0; i < instance.getNbTrips(); i++) {
            if (instance.whetherDriverCanEndAtTrip(i)) {
                double arrivalTime = instance.getTrip(i).getArrivalTime();
                for (int k = 0; k < instance.getNbDepots(); k++) {
                    Depot depot = instance.getDepot(k);
                    if (instance.getTrip(i).getIdOfEndCity() == depot.getIdOfCityAsDepot()) {
                        exprWorkingTime.addTerm(this.varDriverArc[i][depot.getIndexOfDepotAsEndingPoint()], arrivalTime);
                    }
                }
            }
        }

        for (int i = 0; i < instance.getNbTrips(); i++) {
            if (instance.whetherDriverCanStartWithTrip(i)) {
                Trip trip = instance.getTrip(i);
                double departureTime = trip.getDepartureTime();
                for (int k = 0; k < instance.getNbDepots(); k++) {
                    Depot depot = instance.getDepot(k);
                    if (trip.getIdOfStartCity() == depot.getIdOfCityAsDepot()) {
                        exprWorkingTime.addTerm(this.varDriverArc[depot.getIndexOfDepotAsStartingPoint()][i], -departureTime);
                    }
                }
            }
        }
        IloRange constraintMaxWorking = cplex.addLe(exprWorkingTime, instance.getMaxWorkingTime(), "maxWorking");
    }
    private void cnstMaxDrivingTime() throws IloException {
        //Driving time limited Constraint
        IloLinearNumExpr expr = cplex.linearNumExpr();
        for (int i = 0; i < instance.getNbTrips(); i++) {
            double duration = instance.getTrip(i).getArrivalTime() - instance.getTrip(i).getDepartureTime();
            expr.addTerm(this.varDrivingStatusTrip[i], duration);
        }
        IloRange constraint = cplex.addLe(expr, instance.getMaxDrivingTime(), "maxDriving");
    }

    private void cnstFlowForEachTrip() throws IloException {
        //constraint for flow for trip
        for (int i = 0; i < instance.getNbTrips(); i++) {
            IloLinearNumExpr exprFlowEnter = cplex.linearNumExpr();
            IloLinearNumExpr exprFlowOut = cplex.linearNumExpr();
            //first case:Start with i
            if (instance.whetherDriverCanStartWithTrip(i)) {
                for (int p = 0; p < instance.getNbDepots(); p++) {
                    Depot depot = instance.getDepot(p);
                    if (instance.getTrip(i).getIdOfStartCity() == depot.getIdOfCityAsDepot()) {
                        exprFlowEnter.addTerm(this.varDriverArc[depot.getIndexOfDepotAsStartingPoint()][i], 1);
                    }

                }
            }
            //second case: Trip i is the last trip for ending
            if (instance.whetherDriverCanEndAtTrip(i)) {
                for (int p = 0; p < instance.getNbDepots(); p++) {
                    Depot depot = instance.getDepot(p);
                    if (instance.getTrip(i).getIdOfEndCity() == depot.getIdOfCityAsDepot()) {
                        exprFlowOut.addTerm(this.varDriverArc[i][depot.getIndexOfDepotAsEndingPoint()], 1);
                    }
                }
            }
            //third case: trip i is in the middle has former and later trip  j
            for (int j = 0; j < instance.getNbTrips(); j++) {
                if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <=this.instance.getMaxPlanTime()) {
                    exprFlowOut.addTerm(this.varDriverArc[i][j], 1);
                }
                if (instance.getConnectionTimeAfterClearNonValidArc(j, i) <=this.instance.getMaxPlanTime()) {
                    exprFlowEnter.addTerm(this.varDriverArc[j][i], 1);
                }
            }
            IloConstraint constraintEndDepotAndEndArc = cplex.addEq(exprFlowEnter, exprFlowOut, "FlowTrip" + i);
        }
    }

    private void cnstFlowOfEndingDepot() throws IloException {
        //            //constraint end depot and ending trip
        for (int p = 0; p < instance.getNbDepots(); p++) {
            Depot depot = instance.getDepot(p);
            IloLinearNumExpr exprDepotSink = cplex.linearNumExpr();
            exprDepotSink.addTerm(this.varDepotSink[p], 1);

            IloLinearNumExpr exprTripDepot = cplex.linearNumExpr();
            for (int i = 0; i < instance.getNbTrips(); i++) {
                if (instance.whetherDriverCanEndAtTrip(i)) {
                    if (depot.getIdOfCityAsDepot() == instance.getTrip(i).getIdOfEndCity()) {
                        int endDepotIndex = this.instance.getDepot(p).getIndexOfDepotAsEndingPoint();
                        exprTripDepot.addTerm(this.varDriverArc[i][endDepotIndex], 1);
                    }
                }
            }
            IloConstraint constraintEndDepotAndEndArc = cplex.addEq(exprDepotSink, exprTripDepot, "FlowConstraint end depot" + p);
        }
    }

    private void cnstFlowOfStartingDepot() throws IloException {
        //constraint start depot and starting trip
        for (int p = 0; p < instance.getNbDepots(); p++) {
            Depot depot = instance.getDepot(p);
            IloLinearNumExpr exprSourceDepot = cplex.linearNumExpr();
            IloLinearNumExpr exprDepotTrip = cplex.linearNumExpr();
            exprSourceDepot.addTerm(this.varSourceDepot[p], 1);
            for (int i = 0; i < instance.getNbTrips(); i++) {
                if (instance.whetherDriverCanStartWithTrip(i)) {
                    if (instance.getTrip(i).getIdOfStartCity() == depot.getIdOfCityAsDepot()) {
                        int startDepotIndex = this.instance.getDepot(p).getIndexOfDepotAsStartingPoint();
                        exprDepotTrip.addTerm(this.varDriverArc[startDepotIndex][i], 1);
                    }
                }
            }
            IloConstraint constraintStartDepotAndStartArc = cplex.addEq(exprSourceDepot, exprDepotTrip, "DepotFlow" + p);
        }
    }

    private void cnstSameStartingAndEndingDepot() throws IloException {
        //constraint same start and end depot
        for (int p = 0; p < this.instance.getNbDepots(); p++) {
            IloLinearNumExpr exprSource = cplex.linearNumExpr();
            IloLinearNumExpr exprSink = cplex.linearNumExpr();
            exprSource.addTerm(this.varSourceDepot[p], 1);
            exprSink.addTerm(this.varDepotSink[p], 1);
            IloConstraint constraintSameStartEndDepot = cplex.addEq(exprSource, exprSink, p + " So&Si");
        }
    }

    //Object function \sum(c_ij^2*x_ij)+\sum(c_ij^3 * y_ij)-\sum(\lameda_i ^ \sum x_ij) +.....+ M^2+  \Gamma
    private void defineObjectiveFunction() throws IloException {
        double fixedValueInObjective = instance.getFixedCostForDriver() - this.dualSolutionOfRMPConstraintNbAvailableDriver;
        IloLinearNumExpr obj = cplex.linearNumExpr();
        obj.setConstant(fixedValueInObjective);//add the constant to the objective
        // System.out.println("check subProblem fixed " + obj);

        for (int i = 0; i < this.instance.getNbTrips(); i++) {
            for (int j = 0; j < this.instance.getNbTrips(); j++) {
                if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {
                    obj.addTerm(instance.getIdleTimeCostForDriver(i, j), this.varDriverArc[i][j]);//idle time cost
                }
            }
        }
        for (int i = 0; i < this.instance.getNbTrips(); i++) {
            for (int j = 0; j < this.instance.getNbTrips(); j++) {
                if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {
                    obj.addTerm(instance.getCostForChangeOver( ), this.varChangeOver[i][j]);// changeoverCost
                }
            }
        }

        //\sum\sum -\lamda * x_i_j
        for (int i = 0; i < instance.getNbTrips(); i++) {
            if (instance.whetherDriverCanEndAtTrip(i)) {
                int idOfCityEnding = instance.getTrip(i).getIdOfEndCity();
                for (int p = 0; p < instance.getNbDepots(); p++) {
                    Depot depot = instance.getDepot(p);
                    if (depot.getIdOfCityAsDepot() == idOfCityEnding) {
                        obj.addTerm(0, varDriverArc[i][depot.getIndexOfDepotAsEndingPoint()]);//modify the dual of masterProblem coefficient 0

                    }
                }
            }

            for (int j = 0; j < instance.getNbTrips(); j++) {
                if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {
                    obj.addTerm(0, varDriverArc[i][j]); //modify the dual of masterProblem coefficient 0
                }
            }
        }

        //\sum\sum -\beta * x_i
        for (int i = 0; i < instance.getNbTrips(); i++) {
            obj.addTerm(0, varDrivingStatusTrip[i]); //modify the dual of masterProblem coefficient 0
        }

        //-\sum\sum shortConnection * \zeta_ij
        for (int i = 0; i < this.instance.getNbTrips(); i++) {
            for (int j = 0; j < this.instance.getNbTrips(); j++) {
                if (instance.getConnectionTimeAfterClearNonValidArc(i, j) == instance.getShortConnectionTimeForDriver()) {
                    obj.addTerm(0, varDriverArc[i][j]);
                }
            }
        }
        IloObjective objective = cplex.addMinimize(obj);
    }

    private void defineDecisionVariables() throws IloException {
        //define variable
        this.varSourceDepot = new IloNumVar[this.instance.getNbDepots()];
        this.varDepotSink = new IloNumVar[this.instance.getNbDepots()];
        this.varDriverArc = new IloNumVar[this.instance.getNbTrips() + 2 * this.instance.getNbDepots()][this.instance.getNbTrips() + 2 * this.instance.getNbDepots()];
        this.varDrivingStatusTrip = new IloNumVar[this.instance.getNbTrips()];
        this.varChangeOver = new IloNumVar[this.instance.getNbTrips()][this.instance.getNbTrips()];

        //the range of decision variable
        for (int p = 0; p < instance.getNbDepots(); p++) {
            this.varSourceDepot[p] = this.cplex.boolVar("x_source_" + p);
        }
        for (int p = 0; p < instance.getNbDepots(); p++) {
            this.varDepotSink[p] = this.cplex.boolVar("x_" + p + "_sink");
        }
        for (int i = 0; i < 2 * instance.getNbDepots() + instance.getNbTrips(); i++) {
            for (int j = 0; j < 2 * instance.getNbDepots() + instance.getNbTrips(); j++) {
                this.varDriverArc[i][j] = this.cplex.boolVar("x_" + i + "_" + j);
            }
        }
        for (int i = 0; i < instance.getNbTrips(); i++) {
            this.varDrivingStatusTrip[i] = this.cplex.boolVar("o" + "_" + i);
        }

        for (int i = 0; i < instance.getNbTrips(); i++) {
            for (int j = 0; j < instance.getNbTrips(); j++) {
                this.varChangeOver[i][j] = this.cplex.boolVar("y" + "_" + i + "_" + j);
            }
        }
    }

    @Override
    public String toString() {
        return "SubProblemSolvedByCplex{" +
                "instance=" + instance +
                ", MasterProblem=" + masterProblem +
                '}';
    }

    public static void main(String[] args) throws IloException, IOException {
//     3.  In your test, you should ensure that the following operations are done in that order :
//        - define and initialize a master problem
//        - define and initialize a sub problem
//        - solve the RMP of the master problem (if you do not solve it, there will not be any dual ...)
//        - then solve the sub problem (at that time the dual values will exist)
        InstanceReader reader = new InstanceReader("inst_nbCity05_Size180_Day1_nbTrips050_combPer0.0.txt");
        Instance instance = reader.readFile();
        System.out.println(instance);

        SchedulesReader schedulesReader = new SchedulesReader("feaSol_nbCity05_Size180_Day1_nbTrips050_combPer0.0.txt", instance);
        Solution initialSchedules = schedulesReader.readFile();

        MasterProblem masterProblem = new MasterProblem(instance, initialSchedules);

        // MasterProblem masterProblem = new MasterProblem(instance);//--- define and initialize a master problem
        SubProblemSolvedByCplex subProblemSolvedByCplex = new SubProblemSolvedByCplex(instance, masterProblem);//--- define and initialize a sub problem

        masterProblem.solveRMPWithCplex();//--- solve the RMP

        //masterProblem.getDualSolutionOfRMP();
        subProblemSolvedByCplex.solveSubProblemWithCplex();//--- solve the subP

    }


}
