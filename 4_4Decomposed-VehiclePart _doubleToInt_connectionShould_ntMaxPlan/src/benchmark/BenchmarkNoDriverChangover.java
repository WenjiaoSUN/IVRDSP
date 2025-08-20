package benchmark;

import Instance.Instance;
import Instance.InstanceReader;
import Solution.Schedules;
import Solution.SchedulesReader;
import Solution.Routes;
import Solver.SolverBasedOnDriverSchedulesWithoutConsiderChangeover;
import ilog.concert.IloException;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.HashMap;

public class BenchmarkNoDriverChangover {
        private static String directory = "instances"; // in order to read the instances

        private static String scheduleDirectory = "schedules"; //in order to read the schedules obtained from the first phase
        //C:\Users\wsun\IdeaProjects\4(3)Decomposed-VehiclePart\

        //Different1(in total 4)---dont forger comment the extra constriant which am to gain the warmFiles
        private static String warmSecondPhaseDirectory="warmFiles";// this is to read the warmSolution getFrom extra constraints

        private static String outputFile = "results.csv";

//    private static String statisticsFile="statistics.csv";// here is to give a statistics result on the solution

        private static String solutionDirectory = "solutions";// in order to put the solutions in this direction
        private static PrintWriter writer;//this is for the output csv file
        private static boolean whetherSolveRelaxationProblem =false;
        private static  boolean whetherConsiderChangeOverCost=false;
        private static PrintWriter writerSolution;

        public static void main(String[] args) throws IloException {
            read(args);
            try {
                solveFromFiles();
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        }

        public static void read(String[] args) {
            HashMap<String, String> options = new HashMap<>();
            for (int i = 0; i < args.length; i++) {
                String arg = args[i];
                i++;
                String val = args[i];
                options.put(arg, val);
            }

            if (options.containsKey("-d")) {
                directory = options.get("-d");
            }

            if (options.containsKey("-schedules")) {
                scheduleDirectory= options.get("-schedules");
            }
            //Different2
            if(options.containsKey("-warmFiles")){
                warmSecondPhaseDirectory=options.get("-warmFiles");
            }

            if (options.containsKey("-outF")) {
                outputFile = options.get("-outF");
            }


            if(options.containsKey("-solutions")){
                solutionDirectory=options.get("-solutions");
            }

        }

        public static void solveFromFiles() throws IloException, IOException {
            try {
                writer = new PrintWriter(outputFile);
            } catch (FileNotFoundException e) {
                throw new RuntimeException(e);
            }
            writer.println("name,minPlanTime,maxPlanTime,shortConTimeDriver,shortConTimeVehicle,maxDrivingTime,maxWorkingTime," +
                    "nbCities,nbTrips,maxPercentCombine,nbNodes,nbArcs,maxNbDriverAvailable,maxNbVehicleAvailable,lb,ub,gap(%)," +
                    "totalCost,totalFixedCost,fixedCostForDrivers,fixedCostForVehicles,totalIdleTimeCost,idleTimeCostForDrivers,idleTimeCostForVehicles,changeOverCost," +
                    "nbDrivers,nbVehicles,elapsedTime(sec),");
            writer.flush();// write it into the csv result file


            File f = new File(directory);

            if (f.isDirectory()) {
                File[] listOfFiles = f.listFiles();
                for (int i = 0; i < listOfFiles.length; i++) {
                    File fileI = listOfFiles[i];
                    String fileName = fileI.getName();// this is the instance file name

                    String scheduleFileName = "scheduleSolution_" + fileName;// this is for read the schedules obtained from CG
                    String scheduleFilePath = scheduleDirectory + "\\" + scheduleFileName;
                    System.out.println(scheduleFilePath);
                    System.out.println(scheduleFileName);


                    //this part is  in order to output the standard solution in a designed path
//                String solutionFileName = "solution_" + fileName;
                    String solutionFileName = "routeSolution_" + fileName;// this is before we want to fixed the varibles to have solution as warmFile
                    File solutionFile = new File(solutionDirectory, solutionFileName);

                    try {
                        writerSolution = new PrintWriter(solutionFile);
                        if (fileName.startsWith("inst_") && fileName.endsWith(".txt")) {
                            InstanceReader instanceReader = new InstanceReader(fileI.getAbsolutePath());
                            Instance instance = instanceReader.readFile();

                            SchedulesReader schedulesReader = new SchedulesReader(scheduleFilePath, instance);
                            Schedules driverSchedules = schedulesReader.readFile();

                            //the following two line is when we solve with no warm file and also no consider changeoverCost
                            SolverBasedOnDriverSchedulesWithoutConsiderChangeover solverBasedOnDriverSchedulesWithoutConsiderChangeover = new SolverBasedOnDriverSchedulesWithoutConsiderChangeover(instance, driverSchedules);
                            Routes routes = solverBasedOnDriverSchedulesWithoutConsiderChangeover.solveWithCplex();



                            //This part is to write the solution in a standard format in a text
                            writerSolution.println("//instance");
                            writerSolution.println(instance.getNameOfInstance());
//                    Solver solver = new Solver(instance);
//                    Solution sol = solver.solveWithCplex();
                            //This follow part is for the Excel part
                            writer.print(instance.getNameOfInstance() + ",");
                            writer.print("15" + ",");
                            writer.print(instance.getMaxPlanTime() + ",");
                            writer.print(instance.getShortConnectionTimeForDriver() + ",");
                            writer.print(instance.getShortConnectionTimeForVehicle() + ",");
                            writer.print(instance.getMaxDrivingTime() + ",");
                            writer.print(instance.getMaxWorkingTime() + ",");
                            writer.print(instance.getNbCities() + ",");
                            writer.print(instance.getNbTrips() + ",");
                            writer.print(instance.getMaxPercentageOfCombinedTrip() + ",");
                            writer.print(instance.getNbNodes() + ",");
                            writer.print(instance.getNbArcs() + ",");
//                    writer.print(solver.getLowerBound() + ",");
//                    writer.print(solver.getUpperBound() + ",");
//                    writer.print(solver.getGap() + ",");
                            writer.print(instance.getMaxNbDriverAvailable() + ",");
                            writer.print(instance.getMaxNbVehicleAvailable() + ",");

                                writer.print(solverBasedOnDriverSchedulesWithoutConsiderChangeover.getLowerBound() + ",");
                                writer.print(solverBasedOnDriverSchedulesWithoutConsiderChangeover.getUpperBound() + ",");
                                writer.print(solverBasedOnDriverSchedulesWithoutConsiderChangeover.getGap() + ",");
                                if (routes != null) {
                                    // this following part is for the output of Excel
                                    writer.print(routes.getTotalCost() + ",");
                                    writer.print(routes.getFixedCostForAllVehiclesInPlanning() + ",");
                                    writer.print(routes.getIdleTimeCostOfAllVehiclesInPlanning() + ",");
                                    writer.print(routes.getNbVehicleInSolution() + ",");

                                    //here is for the solution files
                                    writerSolution.println("//nbVehicles in the solution ");
                                    writerSolution.println(routes.getRoutes().size());
                                    writerSolution.println("//total cost of the vehicle route solution");
                                    writerSolution.println(routes.getTotalCost());
                                    writerSolution.println("//vehicle routes in the solution: idVehicle, nbTrips, idStDepot, [idTrips], idEnDepot");
                                    for(int r=0;r<routes.getNbVehicleInSolution();r++){
                                        writerSolution.println("vehicle "+r+" "+routes.getRoutes().get(r));
                                    }
                                } else {
                                    writer.print(0 + ",");
                                    writer.print(0 + ",");
                                    writer.print(0 + ",");
                                    writer.print(0 + ",");
                                }

                            writer.print(solverBasedOnDriverSchedulesWithoutConsiderChangeover.getTimeInSec() + ",");
                            writer.println();
                            writer.flush();
                            writerSolution.println();
                            writerSolution.flush();

                        }
                    } catch (IOException e) {
                        throw new RuntimeException(e);
                    }
                }
            }
            writer.close();

        }


}
