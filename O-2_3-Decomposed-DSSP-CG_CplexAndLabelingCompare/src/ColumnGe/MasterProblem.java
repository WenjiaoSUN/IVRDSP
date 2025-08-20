package ColumnGe;

import Generator.SubPSolByLabelAlgorithmGeneMinRedCostPathsForAllDepots;
import Instance.Instance;
import Instance.InstanceReader;
import Solution.Solution;
import Solution.DriverSchedule;
import Solution.SchedulesReader;
import ilog.concert.*;
import ilog.cplex.IloCplex;

import java.io.IOException;
import java.util.ArrayList;

public class MasterProblem {
    private Instance instance;
    private ArrayList<DriverSchedule> driverSchedules;
    private IloCplex cplex;
    private ArrayList<IloNumVar> varNbTimeSelectTheSchedule;
    private IloNumVar[][] varShortConnectionIsPerformed;
    private IloObjective objective;
    private SubProblemSolvedByCplex subProblemSolvedByCplex;
    private SubPSolByLabelAlgorithmGeneMinRedCostPathsForAllDepots subPSolByLabelAlgorithmGeneMinRedCostPathsForAllDepots;
    private IloRange[] rangeConstraintNbDriver;
    private IloRange[] rangeConstraintOneDriving;
    private IloRange[] rangeConstraintShortConnectionOut;
    private IloRange[] rangeConstraintShortConnectionIn;
    private IloRange[][] rangeConstraintLinkShortConnection;
    private IloRange rangeNbAvailableDriver;
    private IloRange[][] rangeWhetherSelectedShortConnection;
    private static final double EPS = 0.0000001;
    private long remainingTime = 3600000;//limit for each iteration solving pricing problem
    private int iteration;
    private long startTime = System.currentTimeMillis();
    private long finalTimeCost = 0;
    private double initialRMPValueWithOnlyFeasibleSchedulesWeCreate = Double.MAX_VALUE;//this is only use for the group1, not very useful for the other group
    final double epsilon = 0.000001;
    private double totalTimeCostForSolvingSubProblemByCplex = 0;
    private double totalTimeCostForSolvingSubProblemByLabeling = 0;

    private double[] dualSolutionOfRMPConstraintNbDriver;//lambda
    private double[] dualSolutionOfRMPConstraintOneDriverDriving;//beta
    private double[][] dualSolutionOfRMPConstraintLinkShortConnection;//zeta
    private double dualSolutionOfRMPConstraintNbAvailableDriver;//gamma

    public MasterProblem(Instance instance, Solution solution) {
        this.instance = instance;
        this.driverSchedules = new ArrayList<>();
        initializeSchedule(solution);
        System.out.println("Initialize schedules");
        //Comment CPLEX 1:
        this.subProblemSolvedByCplex = new SubProblemSolvedByCplex(this.instance, this);
        this.subPSolByLabelAlgorithmGeneMinRedCostPathsForAllDepots =
                new SubPSolByLabelAlgorithmGeneMinRedCostPathsForAllDepots(this.instance, this);
        this.dualSolutionOfRMPConstraintNbDriver = new double[instance.getNbTrips()];
        this.dualSolutionOfRMPConstraintOneDriverDriving = new double[instance.getNbTrips()];
        this.dualSolutionOfRMPConstraintLinkShortConnection = new double[instance.getNbTrips()][instance.getNbTrips()];
        this.dualSolutionOfRMPConstraintNbAvailableDriver = Double.MAX_VALUE;
    }


    private void initializeSchedule(Solution solution) {
        for (int s = 0; s < solution.getDriverSchedules().size(); s++) {
            DriverSchedule driverSchedule = solution.getDriverSchedules().get(s);
            this.driverSchedules.add(driverSchedule);
        }
    }

    public void createModelRMP() throws IloException {
        this.cplex = new IloCplex();
        //1.1 define decision variables
        defineDecisionVariables();
        //1.2  dual variables
        dualVariables();
        //2. define Objective function
        defineObjectiveFunction();
        //3. addConstraints
        cnstNbDriversInEachTrip();
        cnstOneDrivingInEachTrip();
        cnstOneShortConnectionOut();
        cnstOneShortConnectionIn();
        cnstLinkShortConnectionAndSelectedSchedule();
        cnstEnoughNbDriversForSchedules();
        cnstUpperBoundOfWhetherShortConnectionIsPerformed();
    }

    private void cnstUpperBoundOfWhetherShortConnectionIsPerformed() throws IloException {
        for (int i = 0; i < instance.getNbTrips(); i++) {
            for (int j = 0; j < instance.getNbTrips(); j++) {
                if (instance.getConnectionTime(i, j) <= instance.getShortConnectionTimeForDriver()) {
                    IloLinearNumExpr expr = this.cplex.linearNumExpr();
                    expr.addTerm(1, this.varShortConnectionIsPerformed[i][j]);
                    this.rangeWhetherSelectedShortConnection[i][j] = this.cplex.addLe(expr, 1);
                }
            }
        }
    }

    private void cnstEnoughNbDriversForSchedules() throws IloException {
        IloLinearNumExpr expr = this.cplex.linearNumExpr();
        for (int k = 0; k < this.driverSchedules.size(); k++) {
            expr.addTerm(1, this.varNbTimeSelectTheSchedule.get(k));
        }
        this.rangeNbAvailableDriver = this.cplex.addLe(expr, instance.getNbDriverAvailable());
    }

    private void cnstLinkShortConnectionAndSelectedSchedule() throws IloException {
        //Constraint for the short connection linking constraints
        for (int i = 0; i < instance.getNbTrips(); i++) {
            for (int j = 0; j < instance.getNbTrips(); j++) {
                if (instance.getConnectionTime(i, j) <= instance.getShortConnectionTimeForDriver()) {
                    IloLinearNumExpr expr = this.cplex.linearNumExpr();
                    for (int k = 0; k < this.driverSchedules.size(); k++) {
                        expr.addTerm(this.driverSchedules.get(k).getCoefficientForShortConnectionB(i, j), this.varNbTimeSelectTheSchedule.get(k));
                    }
                    expr.addTerm(-instance.getNbDriverAvailable(), this.varShortConnectionIsPerformed[i][j]);
                    this.rangeConstraintLinkShortConnection[i][j] = this.cplex.addLe(expr, 0, "link" + i + j);
                }
            }
        }
    }

    private void cnstOneShortConnectionIn() throws IloException {
        //Constraints for only one short connection go into i
        for (int i = 0; i < instance.getNbTrips(); i++) {
            IloLinearNumExpr expr = this.cplex.linearNumExpr();
            for (int j = 0; j < instance.getNbTrips(); j++) {
                if (instance.getConnectionTime(j, i) <= instance.getShortConnectionTimeForDriver()) {
                    expr.addTerm(1, this.varShortConnectionIsPerformed[j][i]);
                }
            }
            this.rangeConstraintShortConnectionIn[i] = this.cplex.addLe(expr, 1, "ShortConnectionIn" + i);
        }
    }

    private void cnstOneShortConnectionOut() throws IloException {
        //Constraints for only one short connection going out from i
        for (int i = 0; i < instance.getNbTrips(); i++) {
            IloLinearNumExpr expr = this.cplex.linearNumExpr();
            for (int j = 0; j < instance.getNbTrips(); j++) {
                if (instance.getConnectionTime(i, j) <= instance.getShortConnectionTimeForDriver()) {
                    expr.addTerm(1, this.varShortConnectionIsPerformed[i][j]);
                }
            }
            this.rangeConstraintShortConnectionOut[i] = this.cplex.addLe(expr, 1, "ShortConnectionOut" + i);

        }
    }

    private void cnstOneDrivingInEachTrip() throws IloException {
        //Constraints for have only one driver driving in a trip
        for (int i = 0; i < instance.getNbTrips(); i++) {
            IloLinearNumExpr expr = this.cplex.linearNumExpr();
            for (int k = 0; k < this.driverSchedules.size(); k++) {
                if (this.driverSchedules.get(k).getCoefficientA(i) != 0) {
                    expr.addTerm(this.driverSchedules.get(k).getCoefficientG(i), this.varNbTimeSelectTheSchedule.get(k));
                }
            }
            this.rangeConstraintOneDriving[i] = this.cplex.addEq(expr, 1, "OneDrivingInTrip_" + i);
        }
    }

    private void cnstNbDriversInEachTrip() throws IloException {
        //Constraints for have enough number of drivers in each trip
        for (int i = 0; i < instance.getNbTrips(); i++) {

            IloLinearNumExpr expr = this.cplex.linearNumExpr();
            for (int k = 0; k < this.driverSchedules.size(); k++) {
                expr.addTerm(this.driverSchedules.get(k).getCoefficientA(i), this.varNbTimeSelectTheSchedule.get(k));
            }
            this.rangeConstraintNbDriver[i] = this.cplex.addGe(expr, 1, "nbDriverInTrip_" + i); // here i am not sure it is q_i or just one

        }
    }

    private void defineObjectiveFunction() throws IloException {
        IloLinearNumExpr obj = this.cplex.linearNumExpr();
        for (int k = 0; k < this.driverSchedules.size(); k++) {
            obj.addTerm(this.varNbTimeSelectTheSchedule.get(k), this.driverSchedules.get(k).getCostC());
        }
        this.objective = this.cplex.addMinimize(obj);
    }

    private void dualVariables() {
        //dual value
        this.rangeConstraintNbDriver = new IloRange[this.instance.getNbTrips()];//lameda
        this.rangeConstraintOneDriving = new IloRange[this.instance.getNbTrips()];//beta
        this.rangeConstraintShortConnectionOut = new IloRange[this.instance.getNbTrips()];//xi
        this.rangeConstraintShortConnectionIn = new IloRange[this.instance.getNbTrips()];//eta
        this.rangeConstraintLinkShortConnection = new IloRange[this.instance.getNbTrips()][this.instance.getNbTrips()];//zeta
        //gamma 1 dem
        this.rangeWhetherSelectedShortConnection = new IloRange[this.instance.getNbTrips()][this.instance.getNbTrips()];//alpha
    }

    private void defineDecisionVariables() throws IloException {
        //1 decision variables
        this.varNbTimeSelectTheSchedule = new ArrayList<>();
        this.varShortConnectionIsPerformed = new IloNumVar[instance.getNbTrips()][instance.getNbTrips()];

        for (int k = 0; k < this.driverSchedules.size(); k++) {
            IloNumVar varSelect = cplex.numVar(0, Double.MAX_VALUE, "theta");
            this.varNbTimeSelectTheSchedule.add(varSelect);
        }

        for (int i = 0; i < instance.getNbTrips(); i++) {
            for (int j = 0; j < instance.getNbTrips(); j++) {
                if (instance.getConnectionTime(i, j) <= instance.getShortConnectionTimeForDriver()) {
                    this.varShortConnectionIsPerformed[i][j] = cplex.numVar(0, Double.MAX_VALUE, "rho");
                }
            }
        }
    }

    public int[] solveRMPWithCplex() {// void need to be modified

        try {
            //create the model
            createModelRMP();
            // export the model
            cplex.exportModel("RMP.lp");

            cplex.setParam(IloCplex.Param.TimeLimit, remainingTime / 1000); //here we limit the running time is 1 hour
            cplex.setParam(IloCplex.Param.Threads, 1);
            // solve
            cplex.setOut(System.out);
            cplex.solve();
            System.out.println("MasterProblem obj = " + this.cplex.getObjValue());

            //*******************************Here is to store the dual value in order to give the labeling algorithm use it as a parameter when calculate the reduced cost****************
            for (int i = 0; i < instance.getNbTrips(); i++) {
                this.dualSolutionOfRMPConstraintNbDriver[i] = cplex.getDual(this.rangeConstraintNbDriver[i]);//lambda
            }
            for (int i = 0; i < instance.getNbTrips(); i++) {
                this.dualSolutionOfRMPConstraintOneDriverDriving[i] = cplex.getDual(this.rangeConstraintOneDriving[i]);//beta
            }
            for (int i = 0; i < instance.getNbTrips(); i++) {
                for (int j = 0; j < instance.getNbTrips(); j++) {
                    if (instance.getConnectionTime(i, j) <= instance.getShortConnectionTimeForDriver()) {
                        this.dualSolutionOfRMPConstraintLinkShortConnection[i][j] = cplex.getDual(this.rangeConstraintLinkShortConnection[i][j]);//zeta
                    }
                }
            }
            this.dualSolutionOfRMPConstraintNbAvailableDriver = cplex.getDual(this.rangeNbAvailableDriver);
            //*******************************Here is to store the dual value in order to give the labeling algorithm use it as a parameter when calculate the reduced cost****************


            for (int k = 0; k < this.driverSchedules.size(); k++) {
                if (cplex.getValue(varNbTimeSelectTheSchedule.get(k)) > 0.99) { // Variable in master problem theta
//                    System.out.println("this schedule " + k + " is selected ");
//                    System.out.println("schedule:" + this.driverSchedules.get(k));
                }
            }
            for (int i = 0; i < instance.getNbTrips(); i++) {
                for (int j = 0; j < instance.getNbTrips(); j++) {
                    if (instance.getConnectionTime(i, j) <= instance.getShortConnectionTimeForDriver()) {// Variable in master problem rho
                        if (cplex.getValue(varShortConnectionIsPerformed[i][j]) > 0.99) {
//                            System.out.println(" short connection between trip_" + i + " and trip_" + j+ "is performed, variable value" +cplex.getValue(varShortConnectionIsPerformed[i][j]));
                        }
                    }
                }
            }

        } catch (IloException e) {
            throw new RuntimeException(e);
        }
        return new int[0];
    }

    public double[] getDualFromConstraintNbDriver() {
        double[] dual = new double[instance.getNbTrips()];
        for (int i = 0; i < instance.getNbTrips(); i++) {
            try {
                dual[i] = this.cplex.getDual(this.rangeConstraintNbDriver[i]);
            } catch (IloException e) {
                throw new RuntimeException(e);
            }
        }
        return dual;
    }

    public double[] getDualFromConstraintOneDriving() {
        double[] dual = new double[instance.getNbTrips()];
        for (int i = 0; i < instance.getNbTrips(); i++) {
            try {
                dual[i] = this.cplex.getDual(this.rangeConstraintOneDriving[i]);
            } catch (IloException e) {
                throw new RuntimeException(e);
            }
        }
        return dual;

    }

    public double[] getDualFromConstraintShortConnectionOut() {
        double[] dual = new double[instance.getNbTrips()];
        for (int i = 0; i < instance.getNbTrips(); i++) {
            for (int j = 0; j < instance.getNbTrips(); j++) {
                if (instance.getConnectionTime(i, j) <= instance.getShortConnectionTimeForDriver()) {
                    try {
                        // System.out.println(this.rangeConstraintShortConnectionOut[i]);
                        dual[i] = this.cplex.getDual(this.rangeConstraintShortConnectionOut[i]);
                    } catch (IloException e) {
                        throw new RuntimeException(e);
                    }

                }

            }

        }
        return dual;
    }

    public double[] getDualFromConstraintShortConnectionIn() {
        double[] dual = new double[instance.getNbTrips()];
        for (int i = 0; i < instance.getNbTrips(); i++) {
            for (int j = 0; j < instance.getNbTrips(); j++) {
                if (instance.getConnectionTime(j, i) <= instance.getShortConnectionTimeForDriver()) {
                    try {
                        dual[i] = this.cplex.getDual(this.rangeConstraintShortConnectionIn[i]);
                    } catch (IloException e) {
                        throw new RuntimeException(e);
                    }

                }
            }

        }
        return dual;
    }

    public double[][] getDualFromConstraintLinkShortConnection() {
        double dual[][] = new double[instance.getNbTrips()][instance.getNbTrips()];
        for (int i = 0; i < instance.getNbTrips(); i++) {
            for (int j = 0; j < instance.getNbTrips(); j++) {
                if (instance.getConnectionTime(i, j) <= instance.getShortConnectionTimeForDriver()) {
                    try {
                        dual[i][j] = this.cplex.getDual(this.rangeConstraintLinkShortConnection[i][j]);
                    } catch (IloException e) {
                        throw new RuntimeException(e);
                    }

                }
            }
        }
        return dual;
    }

    public double getDualFromConstraintAvailableDriver() {

        double dual = 0;
        try {
            dual = this.cplex.getDual(this.rangeNbAvailableDriver);
        } catch (IloException e) {
            e.printStackTrace();
        }
        return dual;
    }


    public double[][] getDualFromConstraintWhetherSelectShortConnection() {
        double dual[][] = new double[instance.getNbTrips()][instance.getNbTrips()];
        for (int i = 0; i < instance.getNbTrips(); i++) {
            for (int j = 0; j < instance.getNbTrips(); j++) {
                if (instance.getConnectionTime(i, j) <= instance.getShortConnectionTimeForDriver()) {
                    try {
                        dual[i][j] = this.cplex.getDual(this.rangeWhetherSelectedShortConnection[i][j]);
                    } catch (IloCplex.UnknownObjectException e) {
                        throw new RuntimeException(e);
                    } catch (IloException e) {
                        throw new RuntimeException(e);
                    }
                }

            }
        }
        return dual;
    }

    double finalMasterObjectiveValue = Double.MAX_VALUE;// This is not the real lowerBound
    double finalBestLowerBoundOfMP = 0;//Double.NEGATIVE_INFINITY;// negative infinity? TODO: Check whether here I should put the lower bound be zero?

    double finalIntegerValueOfMasterObjective = Integer.MAX_VALUE;


    //这里是最后一步

    public Solution solve() throws IloException {
        //(0) create the Model
        System.out.println("Here is to solve the first RMP");

        //(1) solve the RMP
        solveRMPWithCplex();
        initialRMPValueWithOnlyFeasibleSchedulesWeCreate = cplex.getObjValue();
        System.out.println("initial RMP value: " + initialRMPValueWithOnlyFeasibleSchedulesWeCreate);

        //*******************************Here is to store the dual value from the master in order to give the labeling algorithm use it****************
        for (int i = 0; i < instance.getNbTrips(); i++) {
            this.dualSolutionOfRMPConstraintNbDriver[i] = cplex.getDual(this.rangeConstraintNbDriver[i]);//lambda
        }
        for (int i = 0; i < instance.getNbTrips(); i++) {
            this.dualSolutionOfRMPConstraintOneDriverDriving[i] = cplex.getDual(this.rangeConstraintOneDriving[i]);//beta
        }
        for (int i = 0; i < instance.getNbTrips(); i++) {
            for (int j = 0; j < instance.getNbTrips(); j++) {
                if (instance.getConnectionTime(i, j) <= instance.getShortConnectionTimeForDriver()) {
                    this.dualSolutionOfRMPConstraintLinkShortConnection[i][j] = cplex.getDual(this.rangeConstraintLinkShortConnection[i][j]);//zeta
                }
            }
        }
        this.dualSolutionOfRMPConstraintNbAvailableDriver = cplex.getDual(this.rangeNbAvailableDriver);
        //*******************************Here is to store the dual value in order to give the labeling algorithm use it****************

        //Comment 2: solve the subProblemSolvedByCplex with Cplex
        this.subProblemSolvedByCplex.initializeModelForSubProblem();//initialize the subProblemSolvedByCplex model without dual coeffi
        double firstStartTimeOfCplexSolveSubProblem = System.currentTimeMillis();
        DriverSchedule bestDriverSchedule = this.subProblemSolvedByCplex.solveSubProblemWithCplex();//when solving change objective function every time, because the dual variable change
        double firstEndTimeOfCplexSolveSubProblem = System.currentTimeMillis();
        double firstDurationOfCplexSolveSubProblem = firstEndTimeOfCplexSolveSubProblem - firstStartTimeOfCplexSolveSubProblem;
        totalTimeCostForSolvingSubProblemByCplex = firstDurationOfCplexSolveSubProblem;
        System.out.println("initial time cost subProblem solved by cplex" + firstDurationOfCplexSolveSubProblem);

//        (2)******************************************************************* below is modified :here we solve subProblem with labeling Algorithm**********************
        double firstStartTimeOfLabelingAlgorithmSolveSubProblem = System.currentTimeMillis();
        ArrayList<DriverSchedule> bestDriverSchedules = subPSolByLabelAlgorithmGeneMinRedCostPathsForAllDepots.generateSchedulesWithMostMinReducedCostAmongAllStartingTrips();
//        System.out.println("best driver schedules from subProblem by using labeling algorithm: "+bestDriverSchedules);
        double firstEndTimeOfLabelingAlgorithmSolveSubProblem = System.currentTimeMillis();
        double firstDurationOfLabelingAlgorithmSolveSubProblem = firstEndTimeOfLabelingAlgorithmSolveSubProblem - firstStartTimeOfLabelingAlgorithmSolveSubProblem;
        System.out.println("initial time cost subProblem solved by labeling algorithm " + firstDurationOfLabelingAlgorithmSolveSubProblem);
        totalTimeCostForSolvingSubProblemByLabeling = firstDurationOfLabelingAlgorithmSolveSubProblem;
        double reducedCostFromSubProblemByUsingLabelingAlgorithm = this.subPSolByLabelAlgorithmGeneMinRedCostPathsForAllDepots.getMostMinReducedCost();
        System.out.println("reduced cost from subProblem solved by labeling algorithm: " + reducedCostFromSubProblemByUsingLabelingAlgorithm);

        boolean reducedCostIsTheSame = (reducedCostFromSubProblemByUsingLabelingAlgorithm == this.subProblemSolvedByCplex.getReducedCostOfSubProblemFromCplex());
        System.out.println("check whether the labeling algorithm reduced cost is the same as cplex: " + reducedCostIsTheSame);
        //*********************************************************************upon is modified****************************************************************************************

        System.out.println("Check 1 the first best lower bound " + finalBestLowerBoundOfMP);

        if (this.getLagrangianLowerBoundOnOptimalValueOfRMP() > finalBestLowerBoundOfMP) {
            finalBestLowerBoundOfMP = this.getLagrangianLowerBoundOnOptimalValueOfRMP();//初始化lower bound 为当前的 lagrangian bound (因为有的问题不需要迭代就可以获得最优解) 跟0当中比较大的那个
        }

        System.out.println("Check 2 the second best lower bound after initialize" + finalBestLowerBoundOfMP);
        //(3) start the iteration
        iteration = 0;

//        Comment 3: the while stop condition :reducedCostFromSubProblemByUsingLabelingAlgorithm
        while (bestDriverSchedule.getReducedCost(this.getDualFromConstraintNbDriver(),
                this.getDualFromConstraintOneDriving(),
                this.getDualFromConstraintLinkShortConnection(),
                this.getDualFromConstraintAvailableDriver())< -EPS) {
            long currentTime = System.currentTimeMillis();
            long iterationElapsedTime = (currentTime - startTime) / 1000;
            if (iterationElapsedTime >= 3600) {//here is to limit the iteration time, if the iteration time is less than 1 hour, then continue
                System.out.println("final iteration is " + iteration);
                System.out.println("final columns is " + varNbTimeSelectTheSchedule.size());
                break;
            }
        //Comment 4: add the bestDriverSchedule
            this.driverSchedules.add(bestDriverSchedule);
            //******************************************************************below is modified according to the labeling Algorithm
//            int nbBestScheduleAdd=0;
//            for (int s = 0; s < bestDriverSchedules.size(); s++) {
//                if(nbBestScheduleAdd<10) {
//                    nbBestScheduleAdd++;
//                    DriverSchedule bestDriverScheduleFromLabelingAlgorithm = bestDriverSchedules.get(s);
//                    this.driverSchedules.add(bestDriverScheduleFromLabelingAlgorithm);
//
//                    IloColumn newColumn = this.cplex.column(objective, bestDriverScheduleFromLabelingAlgorithm.getCostC());//这里需要核实一在目标函数中新增项的系数ck
//                    // System.out.println("add new column with coefficient " + bestDriverScheduleFromLabelingAlgorithm.getCostC());
//
//                    for (int i = 0; i < instance.getNbTrips(); i++) {
//                        newColumn = newColumn.and(cplex.column(this.rangeConstraintNbDriver[i], bestDriverScheduleFromLabelingAlgorithm.getCoefficientA(i)));
//                    }
//
//                    for (int i = 0; i < instance.getNbTrips(); i++) {
//                        newColumn = newColumn.and(cplex.column(this.rangeConstraintOneDriving[i], bestDriverScheduleFromLabelingAlgorithm.getCoefficientG(i)));
//                    }
//
//                    // Is there any problem when add this new column? for the short connection part?
//                    for (int i = 0; i < instance.getNbTrips(); i++) {
//                        for (int j = 0; j < instance.getNbTrips(); j++) {
//                            if (instance.getConnectionTime(i, j) <= instance.getShortConnectionTimeForDriver()) {
//                                newColumn = newColumn.and(cplex.column(this.rangeConstraintShortConnectionOut[i], 0));
//                            }
//                        }
//                    }
//
//                    for (int i = 0; i < instance.getNbTrips(); i++) {
//                        for (int j = 0; j < instance.getNbTrips(); j++) {
//                            if (instance.getConnectionTime(j, i) <= instance.getShortConnectionTimeForDriver()) {
//                                newColumn = newColumn.and(cplex.column(this.rangeConstraintShortConnectionIn[i], 0));
//                            }
//                        }
//                    }
//
//                    for (int i = 0; i < instance.getNbTrips(); i++) {
//                        for (int j = 0; j < instance.getNbTrips(); j++) {
//                            if (instance.getConnectionTime(i, j) <= instance.getShortConnectionTimeForDriver()) {
//                                newColumn = newColumn.and(cplex.column(this.rangeConstraintLinkShortConnection[i][j], bestDriverScheduleFromLabelingAlgorithm.getCoefficientForShortConnectionB(i, j)));
//                            }
//                        }
//                    }
//
//                    newColumn = newColumn.and(cplex.column(this.rangeNbAvailableDriver, 1));
//
//                    IloNumVar x = cplex.numVar(newColumn, 0, Double.MAX_VALUE);
//                    this.varNbTimeSelectTheSchedule.add(x);
//                }
//
//            }
//
//            iteration = iteration + 1;
//            System.out.println("nbIteration: " + iteration);
//            System.out.println("Elapsed time: " + iterationElapsedTime + " seconds");
//
//
//            long beforeCplexSolve = System.currentTimeMillis() - startTime;
//            remainingTime = 3600000 - beforeCplexSolve;
//            System.out.println("remainingTime is: " + remainingTime);
//            //check whether changeover variable need to add? no, it never changes according to the column
//
//            //solve the RMP again
//            solveRMPWithCplex();
//            System.out.println("MasterProblem solve RMP with cplex obj=" + this.getMPObjValue());
            // solve the subProblemSolvedByCplex using labeling
//            bestDriverSchedules = this.subProblemSolvedByCplex.getDriverSchedulesWithMiniReducedCostFromLabelingAlgorithm();
//            System.out.println("solve RMP again with new columns" + bestDriverSchedules);
//            System.out.println("reduced cost from subProblemSolvedByCplex is " + this.subProblemSolvedByCplex.getReducedCostOfSubProblemFromLabelingAlgorithm());


            //************************************************************************************************upon is modified according to the labeling Algorithm

            //************************************************************************************************* below here is the cplex solving subProblemSolvedByCplex
            //Comment 5: add the bestDriverSchedule column into the master problem
            iteration = iteration + 1;
            System.out.println("nbIteration: " + iteration);
            //update the variable in the RMP ( objective and constraints add new coefficient)
            System.out.println("getCostOfSchedule of the best schedule: " + bestDriverSchedule.getCostC());
            System.out.println();
            System.out.println("Elapsed time: " + iterationElapsedTime + " seconds");

            IloColumn newColumn = this.cplex.column(objective, bestDriverSchedule.getCostC());//这里需要核实一在目标函数中新增项的系数ck
            System.out.println("add new column with coefficient " + bestDriverSchedule.getCostC());

            for (int i = 0; i < instance.getNbTrips(); i++) {
                newColumn = newColumn.and(cplex.column(this.rangeConstraintNbDriver[i], bestDriverSchedule.getCoefficientA(i)));
            }

            for (int i = 0; i < instance.getNbTrips(); i++) {
                newColumn = newColumn.and(cplex.column(this.rangeConstraintOneDriving[i], bestDriverSchedule.getCoefficientG(i)));
            }

            for (int i = 0; i < instance.getNbTrips(); i++) {
                for (int j = 0; j < instance.getNbTrips(); j++) {
                    if (instance.getConnectionTime(i, j) <= instance.getShortConnectionTimeForDriver()) {
                        newColumn = newColumn.and(cplex.column(this.rangeConstraintShortConnectionOut[i], 0));
                    }
                }
            }

            for (int i = 0; i < instance.getNbTrips(); i++) {
                for (int j = 0; j < instance.getNbTrips(); j++) {
                    if (instance.getConnectionTime(j, i) <= instance.getShortConnectionTimeForDriver()) {
                        newColumn = newColumn.and(cplex.column(this.rangeConstraintShortConnectionIn[i], 0));
                    }
                }
            }

            for (int i = 0; i < instance.getNbTrips(); i++) {
                for (int j = 0; j < instance.getNbTrips(); j++) {
                    if (instance.getConnectionTime(i, j) <= instance.getShortConnectionTimeForDriver()) {
                        newColumn = newColumn.and(cplex.column(this.rangeConstraintLinkShortConnection[i][j], bestDriverSchedule.getCoefficientForShortConnectionB(i, j)));
                    }
                }
            }

            newColumn = newColumn.and(cplex.column(this.rangeNbAvailableDriver, 1));

            IloNumVar x = cplex.numVar(newColumn, 0, Double.MAX_VALUE);
            this.varNbTimeSelectTheSchedule.add(x);

            long beforeCplexSolve = System.currentTimeMillis() - startTime;
            remainingTime = 3600000 - beforeCplexSolve;
            System.out.println("remainingTime is: " + remainingTime);
            //check whether changeover variable need to add? no, it never changes according to the column
            //solve the RMP again
            solveRMPWithCplex();
            System.out.println("MasterProblem solve RMP with cplex obj=" + this.getMPObjValue());

            //solve the subProblemSolvedByCplex with Cplex();
            double startTimeIterationCplexSolveSubProblem = System.currentTimeMillis();
            bestDriverSchedule = this.subProblemSolvedByCplex.solveSubProblemWithCplex();
            double endTimeIterationCplexSolveSubProblem = System.currentTimeMillis();
            double durationTimeIterationCplexSolveSubProblem = endTimeIterationCplexSolveSubProblem - startTimeIterationCplexSolveSubProblem;
            totalTimeCostForSolvingSubProblemByCplex = totalTimeCostForSolvingSubProblemByCplex + durationTimeIterationCplexSolveSubProblem;

            System.out.println("solve RMP again  by cplex with  new column: " + bestDriverSchedule);
            double reducedCostFromCplexAgain = this.subProblemSolvedByCplex.getReducedCostOfSubProblemFromCplex();
            System.out.println("reduced cost solved by Cplex is: " + this.subProblemSolvedByCplex.getReducedCostOfSubProblemFromCplex());

            //solveWithRMP by labeling algorithm again***************************************************************************************************************************
            bestDriverSchedules = subPSolByLabelAlgorithmGeneMinRedCostPathsForAllDepots.generateSchedulesWithMostMinReducedCostAmongAllStartingTrips();
            reducedCostFromSubProblemByUsingLabelingAlgorithm = subPSolByLabelAlgorithmGeneMinRedCostPathsForAllDepots.getMostMinReducedCost();
            double startTimeIterationLabelingAlgorithmSolveSubProblem = System.currentTimeMillis();

            double endTimeIterationLabelingAlgorithmSolveSubProblem = System.currentTimeMillis();
            double durationTimeIterationLabelingAlgorithmSolveSubProblem = endTimeIterationLabelingAlgorithmSolveSubProblem - startTimeIterationLabelingAlgorithmSolveSubProblem;
            totalTimeCostForSolvingSubProblemByLabeling = totalTimeCostForSolvingSubProblemByLabeling + durationTimeIterationLabelingAlgorithmSolveSubProblem;
            int nbGeneratedLabels = subPSolByLabelAlgorithmGeneMinRedCostPathsForAllDepots.getNbTotalGenerateLabels();
            System.out.println("total nbLabels Generate is:" + nbGeneratedLabels);
            double totalTimeOnDominanceRule = subPSolByLabelAlgorithmGeneMinRedCostPathsForAllDepots.getTotalDominanceTime();
            System.out.println("total time on dominance rule in nanoseconds is: " + totalTimeOnDominanceRule);
            double totalTimeOnDominanceRuleInMicroSecond = totalTimeOnDominanceRule / 1e6;
            System.out.println("total time on dominance rule in MicroSecond is: " + totalTimeOnDominanceRuleInMicroSecond);
            System.out.println("best driver schedules from subProblem by using labeling algorithm: " + bestDriverSchedules);
            System.out.println("reduced cost solved by labeling algorithm is: " + this.subPSolByLabelAlgorithmGeneMinRedCostPathsForAllDepots.getMostMinReducedCost());
            //Comment8: the reduced cost by cplex
            double difference_Cplex_Label = this.subProblemSolvedByCplex.getReducedCostOfSubProblemFromCplex() - this.subPSolByLabelAlgorithmGeneMinRedCostPathsForAllDepots.getMostMinReducedCost();
            boolean reducedCostIsTheSameInIteration = (Math.abs(difference_Cplex_Label) < epsilon);
            System.out.println("check whether the reduced cost is the same again: " + reducedCostIsTheSameInIteration);//here has problem
            // up there is the cplex solving  subProblemSolvedByCplex *****************************************************************************************************
            double LagrangianLowerBoundInCurrentIteration;
            LagrangianLowerBoundInCurrentIteration = this.getLagrangianLowerBoundOnOptimalValueOfRMP();

            if (LagrangianLowerBoundInCurrentIteration >= finalBestLowerBoundOfMP) {
                finalBestLowerBoundOfMP = LagrangianLowerBoundInCurrentIteration;
                System.out.println("final best lower bound is updated to: " + finalBestLowerBoundOfMP);
            }
//            System.out.println("now the Lagrangian lower bound of optimal value is " + this.getLagrangianLowerBoundOnOptimalValueOfRMP());
            System.out.println("Check the current best lower bound from lagrangian bound which should greater than before is " + finalBestLowerBoundOfMP);


            long iterationElapsedTimeAfterCplexSolve = (System.currentTimeMillis() - startTime) / 1000;

            System.out.println("current elapsed time after finishing this iteration is: " + iterationElapsedTimeAfterCplexSolve);

            if (iterationElapsedTimeAfterCplexSolve >= 3600 || remainingTime <= 120000) {//time remaining less than 2 minutes
                System.out.println("final iteration is " + iteration);
                System.out.println("final columns is " + varNbTimeSelectTheSchedule.size());
                break;
            }
        }

        finalMasterObjectiveValue = this.getMPObjValue();
        System.out.println("final master obj=" + this.getMPObjValue());
        System.out.println("final best lower bound: " + finalBestLowerBoundOfMP);


        //After the loop, the variables in varNbTimeSelectTheSchedule are converted to integer (binary) variables using the IloConversion object.
        for (int k = 0; k < this.varNbTimeSelectTheSchedule.size(); k++) {
            IloConversion conv = this.cplex.conversion(this.varNbTimeSelectTheSchedule.get(k), IloNumVarType.Int);
            this.cplex.add(conv);
            //this.getMPObjValue();
        }

        for (int i = 0; i < instance.getNbTrips(); i++) {
            for (int j = 0; j < instance.getNbTrips(); j++) {
                if (instance.getConnectionTime(i, j) <= instance.getShortConnectionTimeForDriver()) {
                    IloConversion conv = this.cplex.conversion(this.varShortConnectionIsPerformed[i][j], IloNumVarType.Int);
                    this.cplex.add(conv);
                }
            }
        }


        //  The final master problem is solved using cplex.solve() after the variables are converted to integer.
        //  after change the variable into integer, it means I had changed my problem structure, so I need to solve the problem again.
        this.cplex.setOut(System.out);

        long beforeTheLastCplexSolve = System.currentTimeMillis();
        if (beforeTheLastCplexSolve >= 3600) {
            this.cplex.setParam(IloCplex.Param.TimeLimit, 300);
            this.cplex.setParam(IloCplex.Param.Threads, 1);
        }
        this.cplex.solve();

        finalIntegerValueOfMasterObjective = this.getMPObjValue();
        System.out.println("Final integer master objective: " + this.getMPObjValue());

//        System.out.println("lagrangian bound here is "+ this.getLagrangianLowerBoundOnOptimalValueOfRMP());


        Solution solutionFromCG = new Solution(this.instance);
        for (int k = 0; k < this.driverSchedules.size(); k++) {
            if (cplex.getValue(this.varNbTimeSelectTheSchedule.get(k)) > 0.999) {
                solutionFromCG.addSchedule(this.driverSchedules.get(k));
            }
        }

        finalTimeCost = (System.currentTimeMillis() - startTime) / 1000;
        System.out.println("final time cost:" + finalTimeCost);

        this.cplex.close();
        return solutionFromCG;

    }

    //********************** Here is to get the dual value for prepare the labeling algorithm************************
    public double getDualValueFromConstraintNbDriver(int idOfTrip) {//lambda
        return this.dualSolutionOfRMPConstraintNbDriver[idOfTrip];
    }

    public double getDualValueFromConstraintOneDriverDriving(int idOfTrip) {//beta
        return this.dualSolutionOfRMPConstraintOneDriverDriving[idOfTrip];
    }

    public double getDualValueFromConstraintLinkShortConnection(int idOfFirstTrip, int idOfSecondTrip) {//zeta
        return this.dualSolutionOfRMPConstraintLinkShortConnection[idOfFirstTrip][idOfSecondTrip];
    }

    public double getDualValueFromConstraintAvailableDriver() {//gamma
        return this.dualSolutionOfRMPConstraintNbAvailableDriver;
    }
    //**************************************************************************************************************

    public double getLagrangianLowerBoundOnOptimalValueOfRMP() throws IloException {
        double LagrangianLowerBound;
        double sumXi = 0;
        double sumEta = 0;
        double sumAlpha = 0;
        double sumZeta = 0;
        for (int i = 0; i < instance.getNbTrips() - 1; i++) {
            for (int j = i + 1; j < instance.getNbTrips(); j++) {
                if (instance.getConnectionTime(i, j) <= instance.getShortConnectionTimeForDriver()) {
                    sumXi = sumXi + this.getDualFromConstraintShortConnectionOut()[i];

                }
            }
        }
//        System.out.println("sumXi "+sumXi);

        for (int i = 1; i < instance.getNbTrips(); i++) {
            for (int j = 0; j < i; j++) {
                if (instance.getConnectionTime(j, i) <= instance.getShortConnectionTimeForDriver()) {
                    sumEta = sumEta + this.getDualFromConstraintShortConnectionIn()[i];

                }
            }
        }
//        System.out.println("sumEta "+sumEta);

        for (int i = 0; i < instance.getNbTrips(); i++) {
            for (int j = 0; j < instance.getNbTrips(); j++) {
                if (instance.getConnectionTime(i, j) <= instance.getShortConnectionTimeForDriver()) {
                    sumAlpha = sumAlpha + this.getDualFromConstraintWhetherSelectShortConnection()[i][j];

                }
            }
        }
//        System.out.println("sumAlpha "+sumAlpha);

        for (int i = 0; i < instance.getNbTrips(); i++) {
            for (int j = 0; j < instance.getNbTrips(); j++) {
                if (instance.getConnectionTime(i, j) <= instance.getShortConnectionTimeForDriver()) {
                    sumZeta = sumZeta + this.getDualFromConstraintLinkShortConnection()[i][j];

                }
            }
        }


        //Comment 7: the lagrangianLowerbound
        LagrangianLowerBound = this.cplex.getObjValue() - sumXi - sumEta - sumAlpha
                + instance.getNbDriverAvailable() * (sumZeta + this.subProblemSolvedByCplex.getReducedCostOfSubProblemFromCplex());

//        LagrangianLowerBound = this.cplex.getObjValue() - sumXi - sumEta - sumAlpha
//                + instance.getNbDriverAvailable() * (sumZeta + subPSolByLabelAlgorithmGeneMinRedCostPathsForAllDepots.getMostMinReducedCost());

        return LagrangianLowerBound;
    }

    public double getFinalMasterObjectiveValue() {
        return finalMasterObjectiveValue;
    }

    public double getFinalLowerBoundOfMP() {
        return finalBestLowerBoundOfMP;
    }

    public double getFinalIntegerValueOfMasterObjective() {
        return finalIntegerValueOfMasterObjective;
    }

    public int getFinalNbIterations() {
        return iteration;
    }

    public int getFinalColumns() {
        return varNbTimeSelectTheSchedule.size();
    }

    public double getMPObjValue() throws IloException {
        return this.cplex.getObjValue();
    }

    public double getFinalTimeCostInSec() {
        return finalTimeCost;
    }

    public double getPercentageGapBetweenFinalIntegerValueOfMasterProblemWithFinalLagrangianLowerBound() {
        //double decimalGap = 100 * (this.finalIntegerValueOfMasterObjective - this.getFinalMasterObjectiveValue()) / this.getFinalIntegerValueOfMasterObjective();
        double decimalGap = 100 * (this.finalIntegerValueOfMasterObjective - this.getFinalLowerBoundOfMP()) / this.getFinalIntegerValueOfMasterObjective();
        return decimalGap;
    }

    public double getInitialRMPValue() {
        return initialRMPValueWithOnlyFeasibleSchedulesWeCreate;
    }

    public double getTotalTimeCostForSolvingSubProblemByCplex() {
        return this.totalTimeCostForSolvingSubProblemByCplex;
    }

    public double getTotalTimeCostForSolvingSubProblemByLabeling() {
        return this.totalTimeCostForSolvingSubProblemByLabeling;
    }

    public static void main(String[] args) throws IloException, IOException {
        InstanceReader reader = new InstanceReader("inst_nbCity05_Size180_Day3_nbTrips150_combPer0.1.txt");//test vehicle example
        //inst_nbCity20_Size300_Day3_nbTrips300_combPer0.1
        Instance instance = reader.readFile(); //this will  read the file
        System.out.println(instance);

        SchedulesReader schedulesReader = new SchedulesReader("feaSol_nbCity05_Size180_Day3_nbTrips150_combPer0.1.txt", instance);
        //scheduleSolution_inst_nbCity05_Size180_Day1_nbTrips020_combPer0.0
        Solution initialSchedules = schedulesReader.readFile();
        System.out.println(initialSchedules);
        System.out.println("initialColumns: " + initialSchedules.getDriverSchedules().size());

        MasterProblem masterProblem = new MasterProblem(instance, initialSchedules);
        masterProblem.solveRMPWithCplex();//这一步仅仅是看RMP的求解情况

        Solution solution = masterProblem.solve();//这一步求解的是最终迭代完之后的最终结果。
        solution.printDriverSchedulingSolutionInFile("sol.txt");
        // 注意这里的结果尽管目标函数值都是95，
        // 但是Pattern的样式确与Cplex求解的结果sol.text 中的不一样
        System.out.println(solution);
        System.out.println("whether solution is feasible: " + solution.whetherSolutionIsFeasible());
        System.out.println("initial columns: " + initialSchedules.getDriverSchedules().size());

        System.out.println("final masterProblem objective Value: " + masterProblem.getFinalMasterObjectiveValue());
        System.out.println("final integer objective value: " + masterProblem.getFinalIntegerValueOfMasterObjective());
        System.out.println("nbOfIteration: " + masterProblem.iteration);
        System.out.println("nbFinalColumns: " + masterProblem.varNbTimeSelectTheSchedule.size());
        System.out.println("final lower bound: " + masterProblem.getFinalLowerBoundOfMP());

        System.out.println("time in sec " + masterProblem.getFinalTimeCostInSec() + " sec");
        System.out.println("gap: " + masterProblem.getPercentageGapBetweenFinalIntegerValueOfMasterProblemWithFinalLagrangianLowerBound() + "%");
        System.out.println("total time in milli second of cplex solving pricing problem: " + masterProblem.getTotalTimeCostForSolvingSubProblemByCplex() + " milli seconds ");
        System.out.println("total time in milli second of labeling algorithm solving pricing problem: " + masterProblem.getTotalTimeCostForSolvingSubProblemByLabeling() + " milli seconds ");


    }

}
