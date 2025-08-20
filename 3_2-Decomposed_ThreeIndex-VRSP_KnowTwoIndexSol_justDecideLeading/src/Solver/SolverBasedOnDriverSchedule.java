package Solver;

import ilog.concert.*;
import ilog.cplex.IloCplex;
import Instance.Vehicle;
import Instance.Instance;
import Instance.InstanceReader;
import Instance.Trip;
import Instance.Depot;
import Instance.Driver;
import Solution.PathForVehicle;
import Solution.Solution;
import Solution.Schedules;
import Solution.DriverSchedule;
import Solution.SchedulesReader;
import Solution.PathForDriver;
import Solution.TripWithDriveInfos;
import Instance.ConflictTripGraph;
import Solution.SolutionOfTwoIndex;
import Solution.VehicleRoute;
import Solution.TripWithWorkingStatus;
import Solution.DriverChangeOverInfor;
import Solution.SolutionOfTwoIndexReader;

import java.io.*;

import java.util.ArrayList;
import java.util.HashSet;

public class SolverBasedOnDriverSchedule {
    private Instance instance;
    private IloCplex cplex;
    private IloNumVar[] varVehicleUse;
    private IloNumVar[] varDriverUse;
    //-------------------------------------------------------
    private IloNumVar[][] varVehicleSourceDepotArc;

    private IloNumVar[][] varVehicleDepotSinkArc;

    private IloNumVar[][] varDriverSourceDepotArc;

    private IloNumVar[][] varDriverDepotSinkArc;
    //-------------------------------------------------------
    private IloNumVar[][][] varVehicleArc; //here is the vehicle variable
    private IloNumVar[][][] varDriverArc; //here is the variable x d i j
    private IloNumVar[][] varDriving; //here is the variable o i d
    private IloNumVar[][] varLeading; // here is the variable l v i
    private IloNumVar[][][] varChangeOver; // here is the variable y d i j describe whether the driver leaving his own place to other place
    private int nbVehicle;
    private int nbDriver;
    private int nbTrip;
    private int nbNodes;  // what is this nbNodes For? give all the vehicle a starting and ending node.....if not use this, what would happen?
    private int nbDepot;
    private double timeInMilliSec;
    private double lowerBound;
    private double upperBound;

    private boolean whetherSolveRelaxationProblem;

    private boolean whetherConsiderChangeOverInModel;

    private SolutionOfTwoIndex solutionOfTwoIndex;


    public SolverBasedOnDriverSchedule(Instance instance) throws IloException {
        this.instance = instance;
        this.nbVehicle = instance.getMaxNbVehicleAvailable();
        this.nbDriver = instance.getMaxNbDriverAvailable();
        this.nbTrip = instance.getNbTrips();
        this.nbDepot = instance.getNbDepots();
        this.nbNodes = nbTrip + 2 * nbDepot;  //this is to avoid the path become a circle
        this.whetherSolveRelaxationProblem = false;
        this.whetherConsiderChangeOverInModel = true;
    }

    public SolverBasedOnDriverSchedule(Instance instance, Boolean whetherSolveRelaxationProblem) throws IloException {
        this(instance);
        this.whetherSolveRelaxationProblem = whetherSolveRelaxationProblem;
    }

    public SolverBasedOnDriverSchedule(Instance instance, SolutionOfTwoIndex solutionOfTwoIndex, Boolean whetherSolveRelaxationProblem) throws IloException {
        this(instance);
        this.solutionOfTwoIndex = solutionOfTwoIndex;
        this.whetherSolveRelaxationProblem = whetherSolveRelaxationProblem;
    }

    public SolverBasedOnDriverSchedule(Instance instance, SolutionOfTwoIndex solutionOfTwoIndex, Boolean whetherSolveRelaxationProblem, boolean whetherConsiderChangeOverInModel) throws IloException {
        this(instance);
        this.solutionOfTwoIndex = solutionOfTwoIndex;
        this.whetherSolveRelaxationProblem = whetherSolveRelaxationProblem;
        this.whetherConsiderChangeOverInModel = whetherConsiderChangeOverInModel;
    }


    public Solution solveWithCplex() {
        int numVars;
        // Get the number of constraints
        int numConstraints;

        try {

            cplex = new IloCplex();
            defineDecisionVariables();//____________________this we update 0625 fixed all the decision variable according to the solutionOfTwoIndex
            defineObjectiveFunction();//____________________this now is still only consider the second phase with just vehicle part and changeoverCost


            //--------------------------------------------
            cnstFixedValueOfTripArcAccordingToTwoIndex();
            cnstFixedValueOfDepotSinkArcAccordingToTwoIndex();
            cnstFixedValueOfSourceDepotArcAccordingToTwoIndex();
            //--------------------------------------------
            //order Constraint
//            cnstForVehicleUseOrder();
            //------------------------------------below this is new
            cnstRelationshipOfVehicleUseAndSourceDepot(); //（2）
            cnstRelationshipOfVehicleSourceDepotArcAndVehicleDepotSinkArc(); //（3）****
            cnstRelationshipOfVehicleSourceDepotArcAndVehicleDepotTripArc(); //（4）
            cnstRelationshipOfVehicleDepotSinkArcAndVehicleDepotTripArc(); //（5）*****
            //--------------------------------------up this is new
            cnstVehicleFlowConstraintForTrip();//(6) Vehicle flow constraint for trip
            cnstNbVehicleInTrip(); //constraint (7)

            cnstOneLeadingVehicleInCombTrip();//constraint (8) 0625
            cnstRelationshipOfVehicleLeadingAndTripArc();//constraint0625

            cnstChangeVehicleBetweenCombinedTripsDuringVehicleShortConnectionTime();//(29)
            cnstChangeOverDuringDriverShortConnectionTime();//(31)

            if (this.whetherConsiderChangeOverInModel) {
                cnstOnlyOnePersonBeDrivingStatus();//(18)
                cnstDrivingTime();//(19)
                cnstOneLeadingVehicleInCombTrip();//constraint (8) key point for this key point for this given two-index solution
                cnstRelationshipOfVehicleLeadingAndTripArc();//constraint (9) key point for this given two-index solution
                //CASE1: constraints including recognize the changeover
//                cnstDrivingAndArc();
                cnstWorkStatusFirst();//(24)
                cnstWorkStatusSecond();//(25)
                cnstChangeVehicleBetweenNormalTrips();//(26) MODIFI0618
                cnstChangeVehicleFromNormalToCombinedTrips();//(27)
//                cnstChangeVehicleFromNormalToCombinedTripsWhenNotSuccessiveToVehicle();//ADD0626
                cnstChangeVehicleFromCombinedToCombinedTrips();//(28)
                cnstChangeOverDuringCombineToCombineWhenNotSuccessiveToVehicle();//Add0618
                cnstChangeVehicleFromCombinedToCombinedTripsCorrespoindingVerLeadingOrder();//Add0619
                cnstVehicleChangeFromCombinedToNormalTrip();//(30)
//                cnstChangeVehicleFromCombinedToNormalTripsWhenNotSuccessiveToVehicle();//ADD0626
                cnstChangeOverDuringDriverShortConnectionTime();//(31)

            }
            // 5. export the model
            cplex.exportModel("modelOfRoutingAndScheduling.lp");
            cplex.setParam(IloCplex.Param.TimeLimit, 3600);//  limit the time is 12 hour 43200 or 1 hour 3600
            cplex.setParam(IloCplex.Param.Threads, 1);
            cplex.setParam(IloCplex.Param.MIP.Tolerances.MIPGap, 1e-06);
//            cplex.setParam(IloCplex.Param.Parallel, 1);
//            cplex.setParam(IloCplex.Param.MIP.Strategy.VariableSelect, 4);//try a less expensive variable selection strategy pseudo reduced costs.
            cplex.setParam(IloCplex.Param.Emphasis.MIP, 1);//this emphasize feasibility over optimality
//            // Enable solution pool
//            cplex.setParam(IloCplex.Param.MIP.Pool.Capacity, 1); // Set solution pool capacity to 1
//
//            // Set relative gap for the solution pool (optional)
//            cplex.setParam(IloCplex.Param.MIP.Pool.RelGap, 0.01); // Stop after finding the first feasible solution

            // ----------------------------------------------here is after the warm start


            // 6. solve
            numVars = cplex.getNcols();
            numConstraints = cplex.getNrows();
            System.out.println("nbVars: " + numVars);
            System.out.println("nbConstraints: " + numConstraints);
            long startTime = System.currentTimeMillis();

            if (cplex.solve()) {
                this.timeInMilliSec = (int) (System.currentTimeMillis() - startTime);
                this.lowerBound = this.cplex.getBestObjValue();  //getBestObjValue will give the low bound
                this.upperBound = this.cplex.getObjValue();
                System.out.println("problem solved !");
                if (this.whetherSolveRelaxationProblem == false) {
                    printSolutionAfterSolve();
                    return getSolutionFromCplex();
                } else {
                    return null;
                }
            } else {
                System.out.println(cplex.getStatus());
                this.timeInMilliSec = (int) (System.currentTimeMillis() - startTime);
                this.lowerBound = 0;
                this.upperBound = Integer.MAX_VALUE;
                return null;
            }
        } catch (IloException e) {
            System.out.println("exception");
            e.printStackTrace();
            System.exit(-1);
        }
        this.cplex.close();
        this.cplex.end();
        return null;

    }


    private void printSolutionAfterSolve() throws IloException {
        // 7. print
        System.out.println("The mini cost of routing and scheduling is " + cplex.getObjValue());
        for (int v = 0; v < nbVehicle; v++) {
            if (cplex.getValue(varVehicleUse[v]) > 0.9999) {
                //System.out.println("vehicle" + v + " is used in the planing");
            }
        }
        for (int v = 0; v < nbVehicle; v++) {
            Vehicle vehicle = instance.getVehicle(v);
            for (int k = 0; k < instance.getNbDepots(); k++) {
                Depot depot = instance.getDepot(k);

                if (cplex.getValue(varVehicleSourceDepotArc[v][k]) > 0.99) {
                    // System.out.println("vehicle" + v + "_source_" + depot.getIndexOfDepotAsStartingPoint() + "=1.0");
                }
                if (cplex.getValue(varVehicleDepotSinkArc[v][k]) > 0.9999) {
                    // System.out.println("vehicle" + v + "_" + depot.getIndexOfDepotAsEndingPoint() + "_sink=1.0");
                }
            }
            for (int i = 0; i < nbTrip; i++) {
                if (instance.whetherVehicleCanStartWithTrip(i)) {
                    for (int k = 0; k < nbDepot; k++) {
                        Depot depot = instance.getDepot(k);
                        if (instance.getTrip(i).getIdOfStartCity() == depot.getIdOfCityAsDepot()) {
                            if (cplex.getValue(varVehicleArc[v][depot.getIndexOfDepotAsStartingPoint()][i]) > 0.9999) {
                                //System.out.println("vehicle" + v + "_" + depot.getIndexOfDepotAsStartingPoint() + "_" + i + "=1.0");
                            }
                        }
                    }
                }

                if (instance.whetherVehicleCanEndAtTrip(i)) {
                    for (int k = 0; k < nbDepot; k++) {
                        Depot depot = instance.getDepot(k);
                        if (instance.getTrip(i).getIdOfEndCity() == depot.getIdOfCityAsDepot()) {
                            if (cplex.getValue(varVehicleArc[v][i][depot.getIndexOfDepotAsEndingPoint()]) == 1) {
                                //System.out.println("vehicle" + v + "_" + i + "_" + depot.getIndexOfDepotAsEndingPoint() + "=1.0");
                            }
                        }
                    }
                }

                for (int j = 0; j < nbTrip; j++) {
                    //check whether there is arc before let cplex get the value
                    if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {
                        if (instance.getIdleTimeCostForVehicle(i, j) < Integer.MAX_VALUE) {//here pay attention: if the value is not less than infinitive, then we couldn't get the value of this variable, because it is not show up in the model
                            // System.out.println("trip_"+i+"trip_"+j);
                            if (cplex.getValue(varVehicleArc[v][i][j]) > 0.999) {
                                // System.out.println("vehicle" + v + "_" + i + "_" + j + "=" + cplex.getValue(varVehicleArc[v][i][j]));
                            }

                        }
                    }

                }
            }
        }

        // here is to print out the changeover of due to the changing status
        if (this.whetherConsiderChangeOverInModel) {

            int nbChangeoverTime = 0;
            //Case1: Print all the variable value including the changeoverCost
            for (int i = 0; i < nbTrip; i++) {
                for (int j = 0; j < nbTrip; j++) {
                    if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {
                        if (instance.getConnectionTime(i, j) <= instance.getMaxPlanTime()) {
                            for (int d = 0; d < this.solutionOfTwoIndex.getSchedules().size(); d++) {
                                if (this.solutionOfTwoIndex.getSchedules().get(d).whetherTwoTripSuccessive(i, j)) {
                                    if (cplex.getValue(varChangeOver[d][i][j]) > 0.9999) {
                                        nbChangeoverTime++;
                                        System.out.println("Changeover_" + d + "_" + i + "_" + j + " value is " + cplex.getValue(varChangeOver[d][i][j]));
                                    }
                                }
                            }
//                }
                        }
                    }
                }
            }
            System.out.println("nbChangeover in the constraints:" + nbChangeoverTime);
        }//else{
        //Case2: print nothing
        //}


        for (int i = 0; i < nbTrip; i++) {
            int idTrip = instance.getTrip(i).getIdOfTrip();
            if (instance.getTrip(i).getNbVehicleNeed() > 1.99) {

                for (int v = 0; v < nbVehicle; v++) {

                    if (cplex.getValue(varLeading[v][idTrip]) > 0.99) {
                        System.out.println("vehicle_" + v + " leading trip_" + idTrip);
                    }
                }
            }
        }

        // here is to print out which vehicle is leading during the combine part
        if (this.whetherConsiderChangeOverInModel) {
            for (int i = 0; i < nbTrip; i++) {
                for (int j = 0; j < nbTrip; j++) {
                    if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {
                        if (instance.getIdleTimeCostForVehicle(i, j) < Integer.MAX_VALUE) {
                            if (instance.getTrip(i).getNbVehicleNeed() > 1) {
                                for (int v = 0; v < nbVehicle; v++) {
                                    Vehicle vehicle = instance.getVehicle(v);
                                    if (cplex.getValue(varVehicleArc[v][i][j]) > 0.9999) {
                                        if (cplex.getValue(varLeading[v][i]) > 0.9999) {
                                            System.out.println("vehicle" + "_" + v + " leading Trip" + "_" + i);
                                        }
                                    }
                                }
                            }

                        }
                    }

                }

            }
        }
        if (this.whetherConsiderChangeOverInModel) {
            //Here is to print out which driver is driving the trip
            for (int d = 0; d < solutionOfTwoIndex.getSchedules().size(); d++) {
                DriverSchedule driverSchedule = this.solutionOfTwoIndex.getSchedules().get(d);
                for (int i = 0; i < driverSchedule.getSchedule().size(); i++) {
                    int idTrip = driverSchedule.getSchedule().get(i).getIdOfTrip();
                    if (cplex.getValue(varDriving[d][idTrip]) > 0.9999) {
                        // System.out.println("driver _"+d+ "is in operating status in trip_" +idTrip);
                    }
                }
            }
        }

    }

    //this constraint is in model constraint (31)
    private void cnstChangeOverDuringDriverShortConnectionTime() throws IloException {
        for (int d = 0; d < solutionOfTwoIndex.getSchedules().size(); d++) {
            DriverSchedule driverSchedule = solutionOfTwoIndex.getSchedules().get(d);
            for (int i = 0; i < nbTrip; i++) {
                for (int j = 0; j < nbTrip; j++) {
                    if (driverSchedule.whetherTwoTripSuccessive(i, j) && instance.getConnectionTime(i, j) <= instance.getShortConnectionTimeForDriver()) {
                        cplex.addEq(varDriverArc[d][i][j], 1);
                        IloLinearNumExpr expr = cplex.linearNumExpr();
                        expr.addTerm(varDriverArc[d][i][j], 1);
                        for (int v = 0; v < nbVehicle; v++) {
                            expr.addTerm(varVehicleArc[v][i][j], -1);
                        }
                        IloRange constraint = cplex.addLe(expr, 0, "shortConnectionDriver");
                        //}
                    }
                }
            }
        }
    }

    //this constraint is about the vehicle change from combined trip to a normal trip, which is (30)
    //either driver drives the leading vehicle in combined trip enter a normal trip; or changeover happen
    private void cnstVehicleChangeFromCombinedToNormalTrip() throws IloException {
        for (int d = 0; d < solutionOfTwoIndex.getSchedules().size(); d++) {
            DriverSchedule driverSchedule = solutionOfTwoIndex.getSchedules().get(d);
            for (int v = 0; v < nbVehicle; v++) {
                for (int i = 0; i < nbTrip; i++) {
                    if (instance.getTrip(i).getNbVehicleNeed() == 2) {
                        for (int j = 0; j < nbTrip; j++) {
                            if (instance.getTrip(j).getNbVehicleNeed() == 1) {
                                if (driverSchedule.whetherTwoTripSuccessive(i, j)) {
                                    cplex.addEq(varDriverArc[d][i][j], 1);
                                    IloLinearNumExpr expr = cplex.linearNumExpr();
                                    expr.addTerm(varDriving[d][i], 1);
                                    expr.addTerm(varLeading[v][i], 1);
                                    expr.addTerm(varDriverArc[d][i][j], 1);
                                    expr.addTerm(varVehicleArc[v][i][j], -1);
                                    expr.addTerm(varChangeOver[d][i][j], -1);
                                    IloRange constraint = cplex.addLe(expr, 2);
                                }
                            }
                        }
                    }
                }
            }
        }

    }

    //0626  when the vehicle have no arc to the driver arc
    //either driver drives the leading vehicle in combined trip enter a normal trip; or changeover happen
    private void cnstChangeVehicleFromCombinedToNormalTripsWhenNotSuccessiveToVehicle() throws IloException {
        for (int d = 0; d < solutionOfTwoIndex.getSchedules().size(); d++) {
            DriverSchedule driverSchedule = solutionOfTwoIndex.getSchedules().get(d);
            for (int v = 0; v < nbVehicle; v++) {
                for (int i = 0; i < nbTrip; i++) {
                    if (instance.getTrip(i).getNbVehicleNeed() == 2) {
                        for (int j = 0; j < nbTrip; j++) {
                            if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()
                                    && instance.getConnectionTime(i, j) >= instance.getShortConnectionTimeForVehicle()
                                    && instance.getConnectionTime(i, j) >= instance.getShortConnectionTimeForDriver()) {
                                if (instance.getTrip(j).getNbVehicleNeed() == 1) {
                                    IloLinearNumExpr expr = cplex.linearNumExpr();
                                    if (driverSchedule.whetherTwoTripSuccessive(i, j)) {
                                        expr.addTerm(varDriving[d][i], 1);
                                        expr.addTerm(varLeading[v][i], 1);
                                        expr.addTerm(varDriverArc[d][i][j], 1);
                                        expr.addTerm(varVehicleArc[v][i][j], 1);
                                        expr.addTerm(varChangeOver[d][i][j], -1);
                                        IloRange constraint = cplex.addLe(expr, 2);
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

    }

    private void cnstChangeVehicleBetweenCombinedTripsDuringVehicleShortConnectionTime() throws IloException {
        for (int v = 0; v < nbVehicle; v++) {
            for (int i = 0; i < nbTrip; i++) {
                if (instance.getTrip(i).getNbVehicleNeed() >= 2) {
                    int nbVehicleInTripI = instance.getTrip(i).getNbVehicleNeed();
                    int min = nbVehicleInTripI;
                    for (int j = 0; j < nbTrip; j++) {
                        if (instance.getTrip(j).getNbVehicleNeed() >= 2) {
                            int nbVehicleInTripJ = instance.getTrip(j).getNbVehicleNeed();
                            if (nbVehicleInTripJ < min) {
                                min = nbVehicleInTripJ;
                            }
                            if (instance.getConnectionTime(i, j) <= instance.getShortConnectionTimeForVehicle()) {
                                IloLinearNumExpr expr = cplex.linearNumExpr();
                                expr.addTerm(varVehicleArc[v][i][j], min - 1);
                                for (int u = 0; u < nbVehicle; u++) {
                                    if (u != v) {
                                        expr.addTerm(varVehicleArc[u][i][j], -1);
                                    }
                                }
                                IloRange constraint = cplex.addLe(expr, 0, "chCo&CoST" + v);
                            }
                        }
                    }
                }
            }
        }
    }

    // this constraint  is about changing vehicles between two combined trips, which is constraint (28)
    // when previous combined lead by v, the latter combined not lead by v, changeover of driver happens
    private void cnstChangeVehicleFromCombinedToCombinedTrips() throws IloException {
        //for (int d = 0; d < nbDriver; d++) {
        for (int d = 0; d < solutionOfTwoIndex.getSchedules().size(); d++) {
            DriverSchedule driverSchedule = solutionOfTwoIndex.getSchedules().get(d);
            for (int v = 0; v < nbVehicle; v++) {
                for (int i = 0; i < nbTrip; i++) {
                    if (instance.getTrip(i).getNbVehicleNeed() >= 2) {
                        for (int j = 0; j < nbTrip; j++) {
                            if (instance.getTrip(j).getNbVehicleNeed() >= 2) {
                                if (driverSchedule.whetherTwoTripSuccessive(i, j)) {
                                    cplex.addEq(varDriverArc[d][i][j], 1);
                                    IloLinearNumExpr expr = cplex.linearNumExpr();
                                    expr.addTerm(varDriverArc[d][i][j], 1);
                                    expr.addTerm(varVehicleArc[v][i][j], 1);
                                    expr.addTerm(varDriving[d][j], 1);
                                    expr.addTerm(varLeading[v][i], 1);
                                    expr.addTerm(varLeading[v][j], -1);
                                    expr.addTerm(varChangeOver[d][i][j], -1);
                                    IloRange constraint = cplex.addLe(expr, 3, "chCo&Co" + d);
                                }
                            }
                        }
                    }
                }
            }
        }
    }


    //add NewConstraints 0619
    private void cnstChangeVehicleFromCombinedToCombinedTripsCorrespoindingVerLeadingOrder() throws IloException {
        for (int d = 0; d < solutionOfTwoIndex.getSchedules().size(); d++) {
            DriverSchedule driverSchedule = solutionOfTwoIndex.getSchedules().get(d);
            for (int v = 0; v < nbVehicle; v++) {
                for (int i = 0; i < nbTrip; i++) {
                    if (instance.getTrip(i).getNbVehicleNeed() >= 2) {
                        for (int j = 0; j < nbTrip; j++) {
                            if (instance.getTrip(j).getNbVehicleNeed() >= 2) {
                                if (driverSchedule.whetherTwoTripSuccessive(i, j)) {
                                    cplex.addEq(varDriverArc[d][i][j], 1);
                                    IloLinearNumExpr expr = cplex.linearNumExpr();
                                    expr.addTerm(varDriverArc[d][i][j], 1);
                                    expr.addTerm(varVehicleArc[v][i][j], 1);
                                    expr.addTerm(varDriving[d][j], 1);
                                    expr.addTerm(varLeading[v][j], 1);
                                    expr.addTerm(varLeading[v][i], -1);
                                    expr.addTerm(varChangeOver[d][i][j], -1);
                                    IloRange constraint = cplex.addLe(expr, 3, "chCo&Co" + d);
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    public void cnstChangeOverDuringCombineToCombineWhenNotSuccessiveToVehicle() throws IloException {
        for (int d = 0; d < solutionOfTwoIndex.getSchedules().size(); d++) {
            DriverSchedule driverSchedule = solutionOfTwoIndex.getSchedules().get(d);
            for (int v = 0; v < nbVehicle; v++) {
                for (int i = 0; i < nbTrip; i++) {
                    if (instance.getTrip(i).getNbVehicleNeed() >= 1.99) {
                        for (int j = 0; j < nbTrip; j++) {
                            if (instance.getTrip(j).getNbVehicleNeed() >= 2) {
                                if (driverSchedule.whetherTwoTripSuccessive(i, j)) {//&& driverSchedule.whetherDriverOperate(i)==driverSchedule.whetherDriverOperate(j))
                                    cplex.addEq(varDriverArc[d][i][j], 1);
                                    IloLinearNumExpr expr = cplex.linearNumExpr();
                                    expr.addTerm(varDriverArc[d][i][j], 1);
                                    expr.addTerm(varDriving[d][i], 1);
                                    expr.addTerm(varLeading[v][j], 1);
                                    expr.addTerm(varVehicleArc[v][i][j], -1);
                                    expr.addTerm(varChangeOver[d][i][j], -1);
                                    IloRange constraint = cplex.addLe(expr, 2, "chNo&CoNotSuccessiveToVehicle" + d);
                                }
                            }
                        }
                    }
                }
            }
        }

    }

    // this constraint  is about changing vehicles between normal trip (one vehicle) to combined trip (several vehicles),
    // either driver drive the leading in v, or changeover occurs  which in paper is (27)
    private void cnstChangeVehicleFromNormalToCombinedTrips() throws IloException {
        //for (int d = 0; d < nbDriver; d++) {
        for (int d = 0; d < solutionOfTwoIndex.getSchedules().size(); d++) {
            DriverSchedule driverSchedule = solutionOfTwoIndex.getSchedules().get(d);
            for (int v = 0; v < nbVehicle; v++) {
                for (int i = 0; i < nbTrip; i++) {
                    if (instance.getTrip(i).getNbVehicleNeed() == 1) {
                        for (int j = 0; j < nbTrip; j++) {
                            if (instance.getTrip(j).getNbVehicleNeed() >= 2) {
                                if (driverSchedule.whetherTwoTripSuccessive(i, j)) {//&& driverSchedule.whetherDriverOperate(i)==driverSchedule.whetherDriverOperate(j))
                                    cplex.addEq(varDriverArc[d][i][j], 1);
                                    IloLinearNumExpr expr = cplex.linearNumExpr();
                                    expr.addTerm(varDriverArc[d][i][j], 1);
                                    expr.addTerm(varVehicleArc[v][i][j], 1);
                                    expr.addTerm(varDriving[d][j], 1);
                                    expr.addTerm(varLeading[v][j], -1);
                                    expr.addTerm(varChangeOver[d][i][j], -1);
                                    IloRange constraint = cplex.addLe(expr, 2, "chNo&Co" + d);
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // ADD 0626this constraint  is about changing vehicles between normal trip (one vehicle) to combined trip (several vehicles),
    // either driver drive the leading in v, or changeover occurs  which in paper is (27)
    private void cnstChangeVehicleFromNormalToCombinedTripsWhenNotSuccessiveToVehicle() throws IloException {
        for (int d = 0; d < solutionOfTwoIndex.getSchedules().size(); d++) {
            DriverSchedule driverSchedule = solutionOfTwoIndex.getSchedules().get(d);
            for (int v = 0; v < nbVehicle; v++) {
                for (int i = 0; i < nbTrip; i++) {
                    if (instance.getTrip(i).getNbVehicleNeed() == 1) {
                        for (int j = 0; j < nbTrip; j++) {
                            if (instance.getTrip(j).getNbVehicleNeed() >= 2) {
                                if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()
                                        && instance.getConnectionTime(i, j) >= instance.getShortConnectionTimeForVehicle()
                                        && instance.getConnectionTime(i, j) >= instance.getShortConnectionTimeForDriver()) {
                                    IloLinearNumExpr expr = cplex.linearNumExpr();
                                    if (driverSchedule.whetherTwoTripSuccessive(i, j)) {//&& driverSchedule.whetherDriverOperate(i)==driverSchedule.whetherDriverOperate(j))
                                        cplex.addEq(varDriverArc[d][i][j], 1);
                                        expr.addTerm(varDriverArc[d][i][j], 1);
                                        expr.addTerm(varVehicleArc[v][i][j], 1);
                                        expr.addTerm(varDriving[d][j], 1);
                                        expr.addTerm(varLeading[v][j], 1);
                                        expr.addTerm(varChangeOver[d][i][j], -1);
                                        IloRange constraint = cplex.addLe(expr, 2, "chNo&Co" + d);
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }


    // this constraint is about changing vehicles between normal trip   which is (26)
    // it describes if drive leave or separates with his original vehicle cause to changeover
    //change Constraints 0618 in the paper count only same status cases
    private void cnstChangeVehicleBetweenNormalTrips() throws IloException {
        for (int d = 0; d < solutionOfTwoIndex.getSchedules().size(); d++) {
            DriverSchedule driverSchedule = solutionOfTwoIndex.getSchedules().get(d);
            for (int i = 0; i < nbTrip; i++) {
                for (int j = 0; j < nbTrip; j++) {
                    if (driverSchedule.whetherTwoTripSuccessive(i, j)) {
                        cplex.addEq(varDriverArc[d][i][j], 1);
                        IloLinearNumExpr expr = cplex.linearNumExpr();
                        expr.addTerm(varDriverArc[d][i][j], 1);
                        expr.addTerm(varDriving[d][i], 1);
                        expr.addTerm(varChangeOver[d][i][j], -1);
                        for (int v = 0; v < nbVehicle; v++) {
                            expr.addTerm(varVehicleArc[v][i][j], -1);
                        }
                        IloRange constraint = cplex.addLe(expr, 1, "chNo&No" + d);

                    }
                }
            }
        }
    }


    // this changeOver constraint is about the work status second constraint, which is (25) in paper
    private void cnstWorkStatusSecond() throws IloException {
        //for (int d = 0; d < nbDriver; d++) {
        for (int d = 0; d < solutionOfTwoIndex.getSchedules().size(); d++) {
            DriverSchedule driverSchedule = solutionOfTwoIndex.getSchedules().get(d);
            for (int i = 0; i < nbTrip; i++) {
                for (int j = 0; j < nbTrip; j++) {
                    if (driverSchedule.whetherTwoTripSuccessive(i, j)) {
                        cplex.addEq(varDriverArc[d][i][j], 1);
                        IloLinearNumExpr expr = cplex.linearNumExpr();
                        expr.addTerm(varDriverArc[d][i][j], 1);
                        expr.addTerm(varDriving[d][j], 1);
                        expr.addTerm(varChangeOver[d][i][j], -1);
                        expr.addTerm(varDriving[d][i], -1);
                        IloRange constraint = cplex.addLe(expr, 1, "statusChangeover_S" + d);
                    }
                }
            }
        }
    }

    //start here, we consider the changeover
    // this constraint is about the work status, which is (24) in paper
    private void cnstWorkStatusFirst() throws IloException {
        //for (int d = 0; d < nbDriver; d++) {
        for (int d = 0; d < solutionOfTwoIndex.getSchedules().size(); d++) {
            DriverSchedule driverSchedule = solutionOfTwoIndex.getSchedules().get(d);
            for (int i = 0; i < nbTrip; i++) {
                for (int j = 0; j < nbTrip; j++) {
                    if (driverSchedule.whetherTwoTripSuccessive(i, j)) {
                        cplex.addEq(varDriverArc[d][i][j], 1);//force the driver arc ==1
                        IloLinearNumExpr expr = cplex.linearNumExpr();
                        expr.addTerm(varDriverArc[d][i][j], 1);
                        expr.addTerm(varDriving[d][i], 1);
                        expr.addTerm(varChangeOver[d][i][j], -1);
                        expr.addTerm(varDriving[d][j], -1);
                        IloRange constraint = cplex.addLe(expr, 1, "staCh_F" + d);
                    }
                }
            }
        }

    }


    // this constraint is about the driving time, which is (19) in the paper
    private void cnstDrivingTime() throws IloException {
        for (int d = 0; d < solutionOfTwoIndex.getSchedules().size(); d++) {
            DriverSchedule driverSchedule = this.solutionOfTwoIndex.getSchedules().get(d);
            int idDriver = driverSchedule.getIdOfDriver();
            IloLinearNumExpr expr = cplex.linearNumExpr();
            for (int i = 0; i < nbTrip; i++) {
                Trip trip = instance.getTrip(i);
                if (driverSchedule.whetherTripPresent(i)) {
                    double departureTime = trip.getDepartureTime();
                    double arrivalTime = trip.getArrivalTime();
                    expr.addTerm(varDriving[idDriver][i], (arrivalTime - departureTime));
                }

            }
            IloRange constraint = cplex.addLe(expr, instance.getMaxDrivingTime(), "D" + idDriver + "drivingTime");
        }
    }

    // this constraint is about only one person drives the vehicle, which is (18) in the paper
    private void cnstOnlyOnePersonBeDrivingStatus() throws IloException {
        for (int i = 0; i < nbTrip; i++) {
            IloLinearNumExpr expr = cplex.linearNumExpr();
            for (int d = 0; d < solutionOfTwoIndex.getSchedules().size(); d++) {
                expr.addTerm(varDriving[d][i], 1);
            }
            IloRange constraint = cplex.addEq(expr, 1, "dri_" + i);
        }
    }


    // this is the constraint (9) for whether v leads in combined trip i limited by whether there is a v perform trip i
    private void cnstRelationshipOfVehicleLeadingAndTripArc() throws IloException {
        for (int i = 0; i < nbTrip; i++) {
            if (instance.getTrip(i).getNbVehicleNeed() > 1.99) {
                for (int v = 0; v < nbVehicle; v++) {
                    IloLinearNumExpr expr = cplex.linearNumExpr();
                    expr.addTerm(varLeading[v][i], 1);
                    //special case
                    if (instance.whetherVehicleCanEndAtTrip(i)) {
                        for (int k = 0; k < nbDepot; k++) {
                            Depot depot = instance.getDepot(k);
                            int indexOfDepotAsEndingPoint = depot.getIndexOfDepotAsEndingPoint();
                            if (instance.getTrip(i).getIdOfEndCity() == depot.getIdOfCityAsDepot()) {
                                expr.addTerm(varVehicleArc[v][i][indexOfDepotAsEndingPoint], -1);
                            }
                        }
                    }
                    for (int j = 0; j < nbTrip; j++) {
                        if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {
                            expr.addTerm(varVehicleArc[v][i][j], -1);
                        }
                    }
                    IloRange constraint = cplex.addLe(expr, 0, "LeadingTrip" + i + "V" + v);
                }
            }
        }
    }


    // this is the constraint (8) for those combined trips, in each only one leading vehicle
    private void cnstOneLeadingVehicleInCombTrip() throws IloException {
        for (int i = 0; i < nbTrip; i++) {
            if (instance.getTrip(i).getNbVehicleNeed() > 1.99) {
                int idTrip = instance.getTrip(i).getIdOfTrip();
                IloLinearNumExpr expr = cplex.linearNumExpr();
                for (int v = 0; v < nbVehicle; v++) {

                    Vehicle vehicle = instance.getVehicle(v);
                    expr.addTerm(varLeading[v][i], 1);

                }
                IloRange constraint = cplex.addEq(expr, 1, "CombTrip" + i + "leadV");
            }
        }

    }


    // this constraint is for combine number of vehicle in each trip, which is (7) in paper
    private void cnstNbVehicleInTrip() throws IloException {
        // count the number of vehicles go out from trip i,
        // in each trip the total number of vehicle arcs equals required number of vehicles
        for (int i = 0; i < nbTrip; i++) {
            IloLinearNumExpr expr = cplex.linearNumExpr();
            for (int v = 0; v < nbVehicle; v++) {
                Vehicle vehicle = instance.getVehicle(v);
                //first case: some vehicle can leave i enter the depot
                // then the vehicle go out to depot, then we need to know where is i end to obtain the out arc
                if (instance.whetherVehicleCanEndAtTrip(i)) {
                    for (int k = 0; k < nbDepot; k++) {
                        Depot depot = instance.getDepot(k);
                        int indexOfDepotAsEndingPoint = depot.getIndexOfDepotAsEndingPoint();
                        if (instance.getTrip(i).getIdOfEndCity() == depot.getIdOfCityAsDepot()) {
                            expr.addTerm(varVehicleArc[v][i][indexOfDepotAsEndingPoint], 1);
                        }
                    }

                }
                // second case some vehicle leave i to another trip j behind
                for (int j = 0; j < nbTrip; j++) {
                    if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {
                        expr.addTerm(varVehicleArc[v][i][j], 1);//------here we need assign the number of vehicles in each trip
                    }
                }
            }
            IloRange constraint = cplex.addEq(expr, instance.getTrip(i).getNbVehicleNeed(), "Trip" + i + "nbV");
        }
    }


    // this FlowConstraint about the trip, which is constraint (6) in paper
    private void cnstVehicleFlowConstraintForTrip() throws IloException {
        for (int v = 0; v < nbVehicle; v++) {
            Vehicle vehicle = instance.getVehicle(v);
            for (int i = 0; i < nbTrip; i++) {
                IloLinearNumExpr exprFlowEnter = cplex.linearNumExpr();
                IloLinearNumExpr exprFlowOut = cplex.linearNumExpr();
                //Starting with trip i
                if (instance.whetherVehicleCanStartWithTrip(i)) {
                    for (int k = 0; k < nbDepot; k++) {
                        Depot depot = instance.getDepot(k);
                        if (instance.getTrip(i).getIdOfStartCity() == depot.getIdOfCityAsDepot()) {
                            exprFlowEnter.addTerm(varVehicleArc[v][depot.getIndexOfDepotAsStartingPoint()][i], 1);
                        }
                    }
                }
                //Ending with trip i
                if (instance.whetherVehicleCanEndAtTrip(i)) {
                    for (int k = 0; k < nbDepot; k++) {
                        Depot depot = instance.getDepot(k);
                        if (instance.getTrip(i).getIdOfEndCity() == depot.getIdOfCityAsDepot()) {
                            exprFlowOut.addTerm(varVehicleArc[v][i][depot.getIndexOfDepotAsEndingPoint()], 1);
                        }
                    }
                }
                //general case
                for (int j = 0; j < nbTrip; j++) {
                    if (instance.getConnectionTimeAfterClearNonValidArc(j, i) <= instance.getMaxPlanTime()) {
                        if (instance.getConnectionTime(j, i) <= instance.getMaxPlanTime())
                            exprFlowEnter.addTerm(varVehicleArc[v][j][i], 1);
                    }

                    if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {
                        if (instance.getConnectionTime(i, j) <= instance.getMaxPlanTime())
                            exprFlowOut.addTerm(varVehicleArc[v][i][j], 1);
                    }

                }
                IloConstraint constraint = cplex.addEq(exprFlowOut, exprFlowEnter, "V" + v + "Trip" + i + "Flow");
            }
        }
    }


    /**
     * new  part about the vehicle and driver use and depot flow constraint
     */
    //__________________________________________________________________________________________________________________

    //constraint (2) for vehicle use and vehicle source and depot arc
    private void cnstRelationshipOfVehicleUseAndSourceDepot() throws IloException {
        for (int v = 0; v < nbVehicle; v++) {
            IloLinearNumExpr exprVehicleUse = cplex.linearNumExpr();
            IloLinearNumExpr exprVehicleSourceDepot = cplex.linearNumExpr();
            exprVehicleUse.addTerm(varVehicleUse[v], 1);
            for (int k = 0; k < nbDepot; k++) {
                exprVehicleSourceDepot.addTerm(varVehicleSourceDepotArc[v][k], 1);
            }
            IloConstraint constraint = cplex.addEq(exprVehicleUse, exprVehicleSourceDepot, "V" + v + "Use&SoDp");
        }
    }

    //constraint (3) for the vehicle source depot and depot sink arc
    private void cnstRelationshipOfVehicleSourceDepotArcAndVehicleDepotSinkArc() throws IloException {
        for (int k = 0; k < nbDepot; k++) {
            Depot depot = instance.getDepot(k);
            int indexOfDepotInModel = depot.getIndexOfDepotAsStartingPoint();
            IloLinearNumExpr exprVehicleSourceDepot = cplex.linearNumExpr();
            IloLinearNumExpr exprVehicleDepotSink = cplex.linearNumExpr();
            for (int v = 0; v < nbVehicle; v++) {
                exprVehicleSourceDepot.addTerm(varVehicleSourceDepotArc[v][k], 1);
                exprVehicleDepotSink.addTerm(varVehicleDepotSinkArc[v][k], 1);
            }
            IloConstraint constraint = cplex.addEq(exprVehicleSourceDepot, exprVehicleDepotSink, "Vehicle Dp" + k + "So&Si");

        }
    }

    //---------------------------------------------------------------------------------------------------------------------------

    //0626 fix xsp= sum(xsp_v) according to two index solution// flow constraint for the depot and the source
    private void cnstFixedValueOfSourceDepotArcAccordingToTwoIndex() throws IloException {
        for (int k = 0; k < instance.getNbDepots(); k++) {
            // here is to calculate the number of vehicle from depot according to two index solution
            Depot depot = instance.getDepot(k);
            int nbVehicleFromDepot_twoIndex = 0;
            for (int V = 0; V < this.solutionOfTwoIndex.getRoutes().size(); V++) {
                VehicleRoute vehicleRoute = this.solutionOfTwoIndex.getRoutes().get(V);
                if (vehicleRoute.getIdOfStartDepot() == depot.getIdOfDepot()) {
                    nbVehicleFromDepot_twoIndex++;
                }
            }
            IloLinearNumExpr exprVehicleSourceDepot = cplex.linearNumExpr();
            for (int v = 0; v < nbVehicle; v++) {
                exprVehicleSourceDepot.addTerm(varVehicleSourceDepotArc[v][k], 1);
            }
            IloConstraint constraint = cplex.addEq(exprVehicleSourceDepot, nbVehicleFromDepot_twoIndex, "Fixed_Dp" + k + "SoFlow");
        }
    }


    //0626 fix xpt= sum(xpt_v) according to two index solution// flow constraint for the depot and the sink
    private void cnstFixedValueOfDepotSinkArcAccordingToTwoIndex() throws IloException {
        for (int k = 0; k < instance.getNbDepots(); k++) {
            // here is to calculate the number of vehicle from depot according to two index solution
            Depot depot = instance.getDepot(k);
            int nbVehicleEndAtDepot_twoIndex = 0;
            for (int V = 0; V < this.solutionOfTwoIndex.getRoutes().size(); V++) {
                VehicleRoute vehicleRoute = this.solutionOfTwoIndex.getRoutes().get(V);
                if (vehicleRoute.getIdOfEndingDepot() == depot.getIdOfDepot()) {
                    nbVehicleEndAtDepot_twoIndex++;
                }
            }
            IloLinearNumExpr exprVehicleDepotSink = cplex.linearNumExpr();
            for (int v = 0; v < nbVehicle; v++) {
                exprVehicleDepotSink.addTerm(varVehicleDepotSinkArc[v][k], 1);
            }
            IloConstraint constraint = cplex.addEq(exprVehicleDepotSink, nbVehicleEndAtDepot_twoIndex, "Fixed_Dp" + k + "SinkFlow");
        }
    }

    //0626 fixed fix xij= sum(xij_v) according to two index solution//

    private void cnstFixedValueOfTripArcAccordingToTwoIndex() throws IloException {
        for (int i = 0; i < nbTrip; i++) {
            int idFirstTrip = instance.getTrip(i).getIdOfTrip();
            for (int j = 0; j < nbTrip; j++) {
                int idSecondTrip = instance.getTrip(j).getIdOfTrip();
                if (instance.getConnectionTimeAfterClearNonValidArc(i, j) < instance.getMaxPlanTime()) {
                    IloLinearNumExpr exprVehicleTripFlowArc = cplex.linearNumExpr();
                    int nbVehicleInArcAccordingToTwoIndex = 0;
                    for (int V = 0; V < this.solutionOfTwoIndex.getRoutes().size(); V++) {
                        VehicleRoute vehicleRoute = this.solutionOfTwoIndex.getRoutes().get(V);
                        if (vehicleRoute.whetherTwoTripSuccessive(idFirstTrip, idSecondTrip)) {
                            nbVehicleInArcAccordingToTwoIndex++;
                        }
                    }
                    for (int v = 0; v < nbVehicle; v++) {
                        exprVehicleTripFlowArc.addTerm(varVehicleArc[v][i][j], 1);
                    }
                    IloConstraint constraint = cplex.addEq(exprVehicleTripFlowArc, nbVehicleInArcAccordingToTwoIndex, "Fixed_VehicleArc_" + i + "_" + j);
                }
            }
        }
    }


    //-----------------------------------------------------------------------------------------------------------------------


    private void cnstRelationshipOfVehicleSourceDepotArcAndVehicleDepotTripArc() throws IloException {
        for (int v = 0; v < nbVehicle; v++) {
            for (int k = 0; k < instance.getNbDepots(); k++) {
                IloLinearNumExpr exprVehicleSourceDepot = cplex.linearNumExpr();
                IloLinearNumExpr exprVehicleDepotTrip = cplex.linearNumExpr();
                exprVehicleSourceDepot.addTerm(varVehicleSourceDepotArc[v][k], 1);
                Depot depot = instance.getDepot(k);
                int indexOfDepotAsStartingPoint = depot.getIndexOfDepotAsStartingPoint();
                for (int j = 0; j < instance.getNbTrips(); j++) {
                    Trip trip = instance.getTrip(j);
                    if (trip.getIdOfStartCity() == depot.getIdOfCityAsDepot()) {//only when the trip start from the depot
                        exprVehicleDepotTrip.addTerm(varVehicleArc[v][indexOfDepotAsStartingPoint][j], 1);
                    }
                }

                IloConstraint constraint = cplex.addEq(exprVehicleSourceDepot, exprVehicleDepotTrip, "V" + v + "Dp" + k + "SoFlow");
            }

        }

    }

    //constraint (5) flow constraint for the depot and sink
    private void cnstRelationshipOfVehicleDepotSinkArcAndVehicleDepotTripArc() throws IloException {
        for (int v = 0; v < nbVehicle; v++) {
            for (int k = 0; k < instance.getNbDepots(); k++) {
                IloLinearNumExpr exprVehicleDepotSink = cplex.linearNumExpr();
                IloLinearNumExpr exprVehicleTripDepot = cplex.linearNumExpr();

                exprVehicleDepotSink.addTerm(varVehicleDepotSinkArc[v][k], 1);

                Depot depot = instance.getDepot(k);
                int indexOfDepotAsEndingPoint = depot.getIndexOfDepotAsEndingPoint();
                for (int i = 0; i < instance.getNbTrips(); i++) {
                    Trip trip = instance.getTrip(i);
                    if (trip.getIdOfEndCity() == depot.getIdOfCityAsDepot()) {//only when the trip start from the depot
                        exprVehicleTripDepot.addTerm(varVehicleArc[v][i][indexOfDepotAsEndingPoint], 1);
                    }
                }
                IloConstraint constraint = cplex.addEq(exprVehicleDepotSink, exprVehicleTripDepot, "V" + v + "Dp" + k + "SiFlow");
            }

        }

    }
    //_______________________________________________________________add constraint of driver part


    //____________________________________
    private void defineObjectiveFunction() throws IloException {
        //3. 定义目标函数 cost for the aircraft part in the objective function
        IloLinearNumExpr obj = cplex.linearNumExpr();
        // add new variable in the objective function
        //cost for using vehicle

        for (int v = 0; v < nbVehicle; v++) {
            obj.addTerm(varVehicleUse[v], instance.getFixedCostForVehicle());
        }

        //cost for vehicle idle time cost
        for (int v = 0; v < nbVehicle; v++) {
            for (int i = 0; i < nbTrip; i++) {

                for (int j = 0; j < nbTrip; j++) {

                    if (instance.getIdleTimeCostForVehicle(i, j) < Integer.MAX_VALUE) {
                        if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {

                            //Attention: this shouldn't be omitted, otherwise it will cause the error, due to the infinite coefficients
                            obj.addTerm(varVehicleArc[v][i][j], instance.getIdleTimeCostForVehicle(i, j));

                        }
                    }
                }
            }
        }

        if (this.whetherConsiderChangeOverInModel) {
            //Case1: objective considering everything including the changeover cost
//          cost of the changeover part here is what i need to modify
            for (int d = 0; d < solutionOfTwoIndex.getSchedules().size(); d++) {
                DriverSchedule driverSchedule = solutionOfTwoIndex.getSchedules().get(d);
                for (int i = 0; i < nbTrip; i++) {
                    int idFirstTrip = instance.getTrip(i).getIdOfTrip();
                    for (int j = 0; j < nbTrip; j++) {
                        int idSecondTrip = instance.getTrip(j).getIdOfTrip();
                        if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {
                            if (driverSchedule.whetherTwoTripSuccessive(idFirstTrip, idSecondTrip)) {
                                if (instance.getCostForChangeOver(i, j) < Integer.MAX_VALUE) {
                                    obj.addTerm(varChangeOver[driverSchedule.getIdOfDriver()][idFirstTrip][idSecondTrip], instance.getCostForChangeOver(i, j));
                                }
                            }
                        }
                    }
                }
            }
        }
        //Case2: objective no consider the changeover
        IloObjective objective11 = cplex.addMinimize(obj);

    }


    // This part is the Decision Variables
    double fixedValue = 1.0;

    private void defineDecisionVariables() throws IloException {
        //1.初始化所有决定变量
        //CASE1: initialize all the variable size including the changeover variable
        //1.the dimension of the aircraft variables
        varVehicleArc = new IloNumVar[nbVehicle][nbNodes][nbNodes];
        // add new variable about using vehicle and driver or not
        varVehicleUse = new IloNumVar[nbVehicle];
        varDriverUse = new IloNumVar[nbDriver];
        varVehicleSourceDepotArc = new IloNumVar[nbVehicle][nbDepot];
        varVehicleDepotSinkArc = new IloNumVar[nbVehicle][nbDepot];
        //________________________________________________________________________________________this is for source and sink for the vehicle
        varDriverSourceDepotArc = new IloNumVar[nbDriver][nbDepot];
        varDriverDepotSinkArc = new IloNumVar[nbDriver][nbDepot];
//        //_________________________________________________________________________________________this is for source and sink for the driver
        //1.For the crew we also use arc form; and we add the variable to describe whether the driver is driving; whether the vehicle is leading;
        //whether the driver change his original place
        varDriverArc = new IloNumVar[nbDriver][nbNodes][nbNodes];
        varDriving = new IloNumVar[nbDriver][nbTrip];


        if (this.whetherConsiderChangeOverInModel == true) {
            varChangeOver = new IloNumVar[nbDriver][nbTrip][nbTrip];
            varLeading = new IloNumVar[nbVehicle][nbTrip];
        }

        //2.变量的类型及取值范围声明
        //variable of vehicle use -type and range
        // variable of vehicle pass which arc ---type and range
        if (this.whetherSolveRelaxationProblem == true) {
            // initialize the  common part of variables type and ranges when solve relaxation and changeover are considered
            for (int v = 0; v < nbVehicle; v++) {
                varVehicleUse[v] = cplex.numVar(0, 1, "x_v_" + v);
            }

            //variable of driver use --type and range
            for (int d = 0; d < nbDriver; d++) {
                varDriverUse[d] = cplex.numVar(0, 1, "x_d_" + d);
            }


            for (int v = 0; v < nbVehicle; v++) {
                for (int p = 0; p < instance.getNbDepots(); p++) {
                    varVehicleSourceDepotArc[v][p] = cplex.numVar(0, 1, "x_v" + v + "_source_" + p);
                }
            }

            for (int v = 0; v < nbVehicle; v++) {
                for (int k = 0; k < instance.getNbDepots(); k++) {
                    varVehicleDepotSinkArc[v][k] = cplex.numVar(0, 1, "x_v" + v + "_" + k + "_sink");
                }
            }

            for (int d = 0; d < nbDriver; d++) {
                for (int p = 0; p < instance.getNbDepots(); p++) {
                    varDriverSourceDepotArc[d][p] = cplex.numVar(0, 1, "x_d" + d + "_source_" + p);
                }
            }

            for (int d = 0; d < nbDriver; d++) {
                for (int k = 0; k < instance.getNbDepots(); k++) {
                    varDriverDepotSinkArc[d][k] = cplex.numVar(0, 1, "x_d" + d + "_" + k + "_sink");
                }
            }
            //___________________________________________________________________________________here is all the new variable
            for (int i = 0; i < nbNodes; i++) {
                for (int j = 0; j < nbNodes; j++) {
                    if (i < this.nbTrip && j < this.nbTrip) {
                        if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {
                            for (int v = 0; v < nbVehicle; v++) {
                                varVehicleArc[v][i][j] = cplex.numVar(0, 1, "x_v" + v + "_" + i + "_" + j);
                            }
                        }
                    } else {
                        for (int v = 0; v < nbVehicle; v++) {
                            varVehicleArc[v][i][j] = cplex.numVar(0, 1, "x_v" + v + "_" + i + "_" + j);
                        }
                    }
                }
            }

            // variables for driver pass which arcs---- type and range
            for (int d = 0; d < nbDriver; d++) {
                for (int i = 0; i < nbNodes; i++) {
                    for (int j = 0; j < nbNodes; j++) {
                        varDriverArc[d][i][j] = cplex.numVar(0, 1, "x_d" + d + "_" + i + "_" + j);
                    }
                }
            }

            // variable for whether diver is driving the arc---- type and range
            for (int d = 0; d < nbDriver; d++) {
                for (int i = 0; i < nbTrip; i++) {
                    varDriving[d][i] = cplex.numVar(0, 1, "o_d" + d + "_" + i);
                }
            }


            if (this.whetherConsiderChangeOverInModel == true) {
                //case1: solve linear relaxation problem and considering all the variables including changeover variable
                // the type of variable whether changeover happen to the driver
                for (int d = 0; d < nbDriver; d++) {// d range change from nbDriver to the size of driver schedules
                    for (int i = 0; i < nbTrip; i++) {
                        for (int j = 0; j < nbTrip; j++) {
                            if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {
                                if (this.solutionOfTwoIndex.getSchedules().get(d).whetherTwoTripSuccessive(i, j)) {
                                    varChangeOver[d][i][j] = cplex.numVar(0, 1, "y_d" + d + "_" + i + "_" + j);
                                }
                            }
                        }
                    }
                }

                // variable the type of variable whether leading the vehicle
                for (int v = 0; v < nbVehicle; v++) {
                    for (int i = 0; i < nbTrip; i++) {
                        varLeading[v][i] = cplex.numVar(0, 1, "l_v" + v + "_" + i);
                    }
                }
            } else {
                //case4: solve integer problem but not consider the change over variable so need to fix the working status now
                for (int s = 0; s < this.solutionOfTwoIndex.getSchedules().size(); s++) {
                    DriverSchedule driverSchedule = this.solutionOfTwoIndex.getSchedules().get(s);
                    int idDriver = driverSchedule.getIdOfDriver();
                    for (int t = 0; t < driverSchedule.getSchedule().size(); t++) {
                        Trip trip = driverSchedule.getSchedule().get(t);
                        int idTrip = trip.getIdOfTrip();
                        boolean whetherDrive = driverSchedule.getSchedule().get(t).getWhetherDriving();
                        if (whetherDrive) {
                            varDriving[idDriver][idTrip].setLB(1);
                            varDriving[idDriver][idTrip].setUB(1);
                        } else {
                            varDriving[idDriver][idTrip].setLB(0);
                            varDriving[idDriver][idTrip].setUB(0);
                        }

                    }
                }
            }
        } else {
            //the following code is to solve the mip
            //-------------------------------------------------------------------------------------------------------use
            //variable of driver use --type and range
            for (int v = 0; v < nbVehicle; v++) {
                //System.out.println("define nbDriverUse"+nbDriver);
                varVehicleUse[v] = cplex.boolVar("x_v_" + v);
            }

            //fixedVehicleUse 0625
            for (int v = 0; v < this.solutionOfTwoIndex.getRoutes().size(); v++) {
                int idVehicle = this.solutionOfTwoIndex.getRoutes().get(v).getIdVehicle();
                varVehicleUse[idVehicle].setLB(fixedValue);
                varVehicleUse[idVehicle].setUB(fixedValue);
            }
            // for those not in vehicle routes, i set the variable is fixed as 0;0625
            for (int v = this.solutionOfTwoIndex.getRoutes().size(); v < nbVehicle; v++) {
                varVehicleUse[v].setLB(0);
                varVehicleUse[v].setUB(0);
            }


            //variable of driver use --type and range
            for (int d = 0; d < nbDriver; d++) {
                //System.out.println("define nbDriverUse"+nbDriver);
                varDriverUse[d] = cplex.boolVar("x_d_" + d);
            }

            //fixed the value of DriverUse 0625
            for (int s = 0; s < this.solutionOfTwoIndex.getSchedules().size(); s++) {
                int idDriver = solutionOfTwoIndex.getSchedules().get(s).getIdOfDriver();
                varDriverUse[idDriver].setLB(fixedValue);
                varDriverUse[idDriver].setUB(fixedValue);
            }

            // for those not in driver schedules, i set the variable is fixed as 0; 0625
            for (int s = this.solutionOfTwoIndex.getSchedules().size(); s < nbDriver; s++) {
                varDriverUse[s].setLB(0);
                varDriverUse[s].setUB(0);
            }
            //-------------------------------------------------------------------------------------------------------use

            //----------------------------------------------------------------------------------------------------------------depot flow----
            //add the new variable for the depot flow
            for (int v = 0; v < nbVehicle; v++) {
                for (int p = 0; p < instance.getNbDepots(); p++) {
                    varVehicleSourceDepotArc[v][p] = cplex.boolVar("x_v" + v + "_source_" + p);
                }
            }

            for (int v = 0; v < nbVehicle; v++) {
                for (int k = 0; k < instance.getNbDepots(); k++) {
                    varVehicleDepotSinkArc[v][k] = cplex.boolVar("x_v" + v + "_" + k + "_sink");
                }
            }


            for (int d = 0; d < nbDriver; d++) {
                for (int p = 0; p < instance.getNbDepots(); p++) {
                    varDriverSourceDepotArc[d][p] = cplex.numVar(0, 1, "x_d" + d + "_source_" + p);
                }
            }

            //fixed the value of DriverSourceDepotArc 0625
            for (int s = 0; s < this.solutionOfTwoIndex.getSchedules().size(); s++) {
                DriverSchedule driverSchedule = this.solutionOfTwoIndex.getSchedules().get(s);
                int idDriver = driverSchedule.getIdOfDriver();
                int idDepot = driverSchedule.getIdOfDepot();
                varDriverSourceDepotArc[idDriver][idDepot].setLB(fixedValue);
                varDriverSourceDepotArc[idDriver][idDepot].setUB(fixedValue);
            }

            for (int d = 0; d < nbDriver; d++) {
                for (int k = 0; k < instance.getNbDepots(); k++) {
                    varDriverDepotSinkArc[d][k] = cplex.numVar(0, 1, "x_d" + d + "_" + k + "_sink");
                }
            }
            //fixed the value of DriverDepotSinkArc 0625
            for (int s = 0; s < this.solutionOfTwoIndex.getSchedules().size(); s++) {
                DriverSchedule driverSchedule = this.solutionOfTwoIndex.getSchedules().get(s);
                int idDepot = driverSchedule.getIdOfDepot();
                int idDriver = driverSchedule.getIdOfDriver();
                varDriverDepotSinkArc[idDriver][idDepot].setLB(fixedValue);
                varDriverDepotSinkArc[idDriver][idDepot].setUB(fixedValue);
            }

            //---------------------------------------------------------------------------------------------------------------depot flow------

            //---------------------------------------------------------------------------------------------------------------Task flow------
            // variables for vehicle pass which arcs---- type and range
            for (int i = 0; i < nbNodes; i++) {
                for (int j = 0; j < nbNodes; j++) {
                    if (i < this.nbTrip && j < this.nbTrip) {
                        if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {
                            for (int v = 0; v < nbVehicle; v++) {
                                varVehicleArc[v][i][j] = cplex.boolVar("x_v" + v + "_" + i + "_" + j);
                                //System.out.println("check define variable " + "x_v" + v + "_" + i + "_" + j);
                            }
                        }
                    } else {
                        for (int v = 0; v < nbVehicle; v++) {
                            varVehicleArc[v][i][j] = cplex.boolVar("x_v" + v + "_" + i + "_" + j);
                        }
                    }
                }
            }

            // variables for driver pass which arcs---- type and range
            for (int d = 0; d < solutionOfTwoIndex.getSchedules().size(); d++) {
                for (int i = 0; i < nbNodes; i++) {
                    for (int j = 0; j < nbNodes; j++) {
                        if (i < nbTrip && j < nbTrip) {
                            if (instance.getConnectionTimeAfterClearNonValidArc(i, j) < instance.getMaxPlanTime()) {
                                varDriverArc[d][i][j] = cplex.boolVar("x_d" + d + "_" + i + "_" + j);
                            }
                        } else {
                            varDriverArc[d][i][j] = cplex.boolVar("x_d" + d + "_" + i + "_" + j);
                        }
                    }
                }
            }
            //fix the varDriverArc 0625
            for (int s = 0; s < solutionOfTwoIndex.getSchedules().size(); s++) {
                DriverSchedule driverSchedule = this.solutionOfTwoIndex.getSchedules().get(s);
                int idOfDriver = driverSchedule.getIdOfDriver();
                int indexDepotAsStartingPoint = driverSchedule.getIndexDepotAsStartingPoint();
                int firstTripId = (int) driverSchedule.getSchedule().get(0).getIdOfTrip();
                int lastTripId = (int) driverSchedule.getSchedule().get(driverSchedule.getSchedule().size() - 1).getIdOfTrip();
                int indexDepotAsEndingPoint = driverSchedule.getIndexDepotAsEndingPoint();
                varDriverArc[idOfDriver][indexDepotAsStartingPoint][firstTripId].setLB(fixedValue);
                varDriverArc[idOfDriver][indexDepotAsStartingPoint][firstTripId].setUB(fixedValue);
                varDriverArc[idOfDriver][lastTripId][indexDepotAsEndingPoint].setLB(fixedValue);
                varDriverArc[idOfDriver][lastTripId][indexDepotAsEndingPoint].setUB(fixedValue);
                for (int i = 0; i < nbTrip; i++) {
                    for (int j = 0; j < nbTrip; j++) {
                        if (driverSchedule.whetherTwoTripSuccessive(i, j)) {
                            varDriverArc[idOfDriver][i][j].setLB(fixedValue);
                            varDriverArc[idOfDriver][i][j].setUB(fixedValue);
                        }
                    }
                }
            }
            //---------------------------------------------------------------------------------------------------------------Task flow-----


            //---------------------------------------------------------------------------------------------------------------Driving status-----

            // variable for whether diver is driving the arc---- type and rang
            //in the second phase this variable is totally be re-decided again,not fixed,
            // not only for the combined trip  but also the non-combined trip
            for (int d = 0; d < nbDriver; d++) {
                for (int i = 0; i < nbTrip; i++) {
                    varDriving[d][i] = cplex.boolVar("o_d" + d + "_" + i);
                }
            }

            //fixed the driving status 0625
            for (int d = 0; d < solutionOfTwoIndex.getSchedules().size(); d++) {
                DriverSchedule driverSchedule = this.solutionOfTwoIndex.getSchedules().get(d);
                int idDriver = driverSchedule.getIdOfDriver();
                for (int t = 0; t < driverSchedule.getSchedule().size(); t++) {
                    TripWithWorkingStatus tripWithWorkingStatus = driverSchedule.getSchedule().get(t);
                    boolean whetherDriving = tripWithWorkingStatus.getWhetherDriving();
                    if (whetherDriving) {
                        varDriving[idDriver][tripWithWorkingStatus.getIdOfTrip()].setLB(fixedValue);
                        varDriving[idDriver][tripWithWorkingStatus.getIdOfTrip()].setUB(fixedValue);
                    } else {
                        varDriving[idDriver][tripWithWorkingStatus.getIdOfTrip()].setLB(0);
                        varDriving[idDriver][tripWithWorkingStatus.getIdOfTrip()].setUB(0);
                    }
                }
            }
            //---------------------------------------------------------------------------------------------------------------Driving status-----

            if (this.whetherConsiderChangeOverInModel) {
                //---------------------------------------------------------------------------------------------------------------ChangeOver status-----
                //Case3: initialize the all variables type and range when solve binary integer problem including the changeover variables
                // the type of variable whether changeover happen to the driver
                for (int d = 0; d < solutionOfTwoIndex.getSchedules().size(); d++) {
                    for (int i = 0; i < nbTrip; i++) {
                        for (int j = 0; j < nbTrip; j++) {
                            if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {
                                if (this.solutionOfTwoIndex.getSchedules().get(d).whetherTwoTripSuccessive(i, j)) {
                                    varChangeOver[d][i][j] = cplex.boolVar("y_d" + d + "_" + i + "_" + j);
                                }
                            }
                        }
                    }
                }

                //fixed driver changeOver variable 0625
                for (int c = 0; c < solutionOfTwoIndex.getChangeOverInfors().size(); c++) {
                    DriverChangeOverInfor driverChangeOverInfor = this.solutionOfTwoIndex.getChangeOverInfors().get(c);
                    int idDriver = driverChangeOverInfor.getIdDriver();
                    int idFirstTrip = driverChangeOverInfor.getIdFirstTrip();
                    int idSecondTrip = driverChangeOverInfor.getIdSecondTrip();
                    varChangeOver[idDriver][idFirstTrip][idSecondTrip].setLB(fixedValue);
                    varChangeOver[idDriver][idFirstTrip][idSecondTrip].setUB(fixedValue);
                }

                //---------------------------------------------------------------------------------------------------------------ChangeOver status-----

                //---------------------------------------------------------------------------------------------------------------leading information---
                // variable the type of variable whether leading the vehicle
                for (int v = 0; v < nbVehicle; v++) {
                    for (int i = 0; i < nbTrip; i++) {
                        varLeading[v][i] = cplex.boolVar("l_v" + v + "_" + i);
                    }
                }
                //---------------------------------------------------------------------------------------------------------------leading information---
            } else {
                //case4: solve integer problem but not consider the change over variable so need to fix the working status now
                for (int s = 0; s < this.solutionOfTwoIndex.getSchedules().size(); s++) {
                    DriverSchedule driverSchedule = this.solutionOfTwoIndex.getSchedules().get(s);
                    int idDriver = driverSchedule.getIdOfDriver();
                    for (int t = 0; t < driverSchedule.getSchedule().size(); t++) {
                        Trip trip = driverSchedule.getSchedule().get(t);
                        int idTrip = trip.getIdOfTrip();
                        boolean whetherDrive = driverSchedule.getSchedule().get(t).getWhetherDriving();
                        if (whetherDrive) {
                            varDriving[idDriver][idTrip].setLB(fixedValue);
                            varDriving[idDriver][idTrip].setUB(fixedValue);
                        } else {
                            varDriving[idDriver][idTrip].setLB(0);
                            varDriving[idDriver][idTrip].setUB(0);
                        }

                    }
                }

            }
        }

    }

    // here is get solution from solver then put into the solution
    private Solution getSolutionFromCplex() throws IloException {
        Solution solution = new Solution(instance);
        //give vehicle path from the cplex solution
        for (int v = 0; v < nbVehicle; v++) {
            if (cplex.getValue(varVehicleUse[v]) > 0.99){//here I change 0 to 0.99
                //System.out.println("Check 1 whether vehicle use "+v+" "+ cplex.getValue(varVehicleUse[v]));
                PathForVehicle pathForVehicle = new PathForVehicle(instance, v);
                Vehicle vehicle = this.instance.getVehicle(v);
                int firstTrip = -1;
                for (int k = 0; k < nbDepot; k++) {
                    Depot depot = instance.getDepot(k);
                    if (cplex.getValue(varVehicleSourceDepotArc[v][k]) > 0.99) {
                        //System.out.println("Check 2:  varVehicle "+v+" "+ " source depot_" +k );
                        for (int i = 0; i < nbTrip; i++) {
                            if (instance.whetherVehicleCanStartWithTrip(i)) {
                                if (instance.getTrip(i).getIdOfStartCity() == depot.getIdOfCityAsDepot()) {
                                    if (cplex.getValue(varVehicleArc[v][depot.getIndexOfDepotAsStartingPoint()][i]) > 0.99) {
                                        // System.out.println("Check 3:  varVehicle "+v+" "+ "start Trip_" +i );
                                        firstTrip = i;
                                        pathForVehicle.addTripInVehiclePath(instance.getTrip(firstTrip));
                                    }
                                }
                            }
                        }
                    }
                }
                // find the other trips for that vehicle
                int currentTrip = firstTrip;
                boolean findNextTrip = true;
                while (findNextTrip) {
                    findNextTrip = false;
                    for (int l = 0; l < this.nbTrip; l++) {
                        if (instance.getConnectionTimeAfterClearNonValidArc(currentTrip, l) <= instance.getMaxPlanTime()) {
                            if (instance.getIdleTimeCostForVehicle(currentTrip, l) < Integer.MAX_VALUE) {
                                if (cplex.getValue(varVehicleArc[v][currentTrip][l]) > 0.99) {
                                    pathForVehicle.addTripInVehiclePath(instance.getTrip(l));
                                    currentTrip = l;
                                    findNextTrip = true;
                                }
                            }
                        }

                    }
                }
                System.out.println(pathForVehicle);
                solution.addPathInSetForVehicle(pathForVehicle);

            }
        }

        //give crew path from cplex solution
        //0625 only have variable driving the solution of driver would change
        if (this.whetherConsiderChangeOverInModel) {
            for (int d = 0; d < solutionOfTwoIndex.getSchedules().size(); d++) {
                PathForDriver pathForDriver = new PathForDriver(instance, d);
                Driver driver = this.instance.getDriver(d);
                DriverSchedule driverSchedule = this.solutionOfTwoIndex.getSchedules().get(d);
                for (int i = 0; i < driverSchedule.getSchedule().size(); i++) {
                    int idOfTrip = driverSchedule.getSchedule().get(i).getIdOfTrip();
                    if (instance.getTrip(idOfTrip).getNbVehicleNeed() == 1) {
                        boolean whetherDriverOperate = false;
                        if (cplex.getValue(varDriving[d][idOfTrip]) > 0.9999) {
                            whetherDriverOperate = true;
                        }
                        int idOfVehicleInTrip = Integer.MAX_VALUE;
                        for (int v = 0; v < solution.getPathForVehicles().size(); v++) {
                            if (solution.getPathForVehicles().get(v).isPresentInPath(instance.getTrip(idOfTrip))) {
                                idOfVehicleInTrip = v;
                            }
                        }
                        TripWithDriveInfos tripWithDriveInfos = new TripWithDriveInfos(instance.getTrip(idOfTrip), idOfVehicleInTrip, whetherDriverOperate);
                        pathForDriver.addTripInDriverPath(tripWithDriveInfos);
                    } else {
                        // here is for the combined trip we want driver driving the leading vehicle
                        // pay attention: passenger is not also in leading vehicle, but we dont calculate the cost from passenger to passenger
                        if (cplex.getValue(varDriving[d][idOfTrip]) > 0.9999) {
                            int idOfVehicleInTrip = Integer.MAX_VALUE;
                            for (int v = 0; v < solution.getPathForVehicles().size(); v++) {

                                if (solution.getPathForVehicles().get(v).isPresentInPath(instance.getTrip(idOfTrip))
                                        && cplex.getValue(varLeading[v][idOfTrip]) > 0.9999
                                ) {
                                    idOfVehicleInTrip = v;
                                }
                            }
                            TripWithDriveInfos tripWithDriveInfos = new TripWithDriveInfos(instance.getTrip(idOfTrip), idOfVehicleInTrip, true);
                            pathForDriver.addTripInDriverPath(tripWithDriveInfos);
                        } else {// now driver is a passenger, we always put the passenger in the leading vehicle (这里不对，万一有short connection,应该把他放在之前的那个车上)
                            int idOfVehicleInTrip = Integer.MAX_VALUE;
                            for (int v = 0; v < solution.getPathForVehicles().size(); v++) {
                                if (solution.getPathForVehicles().get(v).isPresentInPath(instance.getTrip(idOfTrip))
                                        //*******************now i just put the passenger always in the leading vehicle*********
                                        && (cplex.getValue(varLeading[v][idOfTrip]) > 0.9999)) {
                                    //or to simply I just print the solution in the leading one, it will not infulence?
                                    idOfVehicleInTrip = v;
                                }

                            }
                            TripWithDriveInfos tripWithDriveInfos = new TripWithDriveInfos(instance.getTrip(idOfTrip), idOfVehicleInTrip, false);
                            pathForDriver.addTripInDriverPath(tripWithDriveInfos);

                        }

                    }

                }
                System.out.println(pathForDriver);
                solution.addPathInSetForDriver(pathForDriver);
            }

        }

        return solution;
    }

    public double getTimeInSec() {
        return timeInMilliSec / 1000;
    }


    public double getLowerBound() {
        return lowerBound;
    }

    public double getUpperBound() {
        return upperBound;
    }

    public double getGap() {
        double decimalNumber = 100 * (upperBound - lowerBound) / upperBound;
        return decimalNumber;
    }


    @Override
    public String toString() {
        return "SolverBasedOnDriverSchedule{" + '}';
    }


    public static void main(String[] args) throws IloException, IOException {
        InstanceReader reader = new InstanceReader("inst_nbCity05_Size180_Day1_nbTrips050_combPer0.03.txt");
        Instance instance = reader.readFile(); //这个语句将文本的内容就读出来了
        System.out.println(instance);
        boolean whetherConsiderChangeOver = true;
        SolutionOfTwoIndexReader solutionOfTwoIndexReader = new SolutionOfTwoIndexReader("twoIndexSPhaseSolution_inst_nbCity05_Size180_Day1_nbTrips050_combPer0.03.txt", instance);
        SolutionOfTwoIndex solutionOfTwoIndex = solutionOfTwoIndexReader.readFile();

        SolverBasedOnDriverSchedule solverBasedOnDriverSchedule = new SolverBasedOnDriverSchedule(instance, solutionOfTwoIndex, false, true);

        // print solution
        Solution sol = solverBasedOnDriverSchedule.solveWithCplex();
        if (sol != null) {
            sol.printInfile("sol.txt");
            if (whetherConsiderChangeOver) {
                System.out.println("total changeover cost: " + sol.getTotalChangeoverCostForAllDriver());
                System.out.println("nb changeovers: " + sol.getNbChangeOvers());
                System.out.println("nbChangeover per driver because of changing driving status: " + sol.getNbChangeOverPerDriver_Status());
                System.out.println("nb changeovers per driver because of changing vehicle " + sol.getNbChangeOverPerDriver_Vehicle());
            }
        }
        System.out.println(sol);
        System.out.println("totalCost: " + sol.getTotalCost());
        System.out.println("totalFixedCost: " + sol.getTotalFixedCost());

        System.out.println("totalIdleTimeCost: " + sol.getTotalIdleTimeCost());
        System.out.println("totalIdleCostForDriver" + sol.getIdleTimeCostOfAllDriversInPlanning());
        System.out.println("totalIdleCostForVehicle" + sol.getIdleTimeCostOfAllVehiclesInPlanning());

        System.out.println("totalChangeoverCost:" + sol.getTotalChangeoverCostForAllDriver());
        System.out.println("time : " + solverBasedOnDriverSchedule.getTimeInSec() + " s");
        System.out.println("lb : " + solverBasedOnDriverSchedule.getLowerBound());
        System.out.println("ub : " + solverBasedOnDriverSchedule.getUpperBound());
    }

}
