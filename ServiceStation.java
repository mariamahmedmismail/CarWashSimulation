/*
 Ganna Mohamed Abdelrahman 20236024
 Mariam Ahmed Mohamed 20235040
 MennaTullah Hisham Hussein 20236101
 */

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.awt.*;
import java.awt.event.*;
import javax.swing.*;
import javax.swing.border.*;

// MAIN CLASS - Launches the GUI on EDT
public class ServiceStation
{
    public static void main(String[] args)
     {
        // Always start Swing apps on Event Dispatch Thread (EDT)
        SwingUtilities.invokeLater(() -> {
            CarWashGUI gui = new CarWashGUI();
            gui.setVisible(true);
        });
    }
}
// GUI CLASS - Main window and all visual components
class CarWashGUI extends JFrame
{
    // UI Components
    private JTextArea texttimeline;           // Activity log 
    private JPanel panelwaiting;              // Shows cars in queue as buttons
    private JLabel labelqueuecount;           // Shows "3 / 5" waiting
    private JLabel[] pumpLabels;              // One label per wash bay
    private JTextField waitingAreaField, pumpsField, carsField; // Input fields
    private JButton startButton;              // Starts simulation
    private Queue<Car> waitingarea;           // Shared queue of waiting cars
    private Semaphore mutex, empty, full, pumpsemaphore; // Synchronization
    private int queuecapacity;                // Max cars in waiting area
    private int numberofpumps;                // Number of wash bays
    private static int totalnumberofcars = 0; // Total cars to simulate

    private JPanel toppanel;                  // Holds queue + pumps
    private JPanel statusPanel;               // Big status bar at bottom

    // CONSTRUCTOR - Builds the entire GUI
    public CarWashGUI() {
        setTitle("Car Wash Simulation");
        setSize(950, 720);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLocationRelativeTo(null); // Center on screen
        setLayout(new BorderLayout(10, 15));

        //INPUT PANEL
        JPanel inputPanel = new JPanel(new GridLayout(4, 2, 10, 10));
        inputPanel.setBorder(BorderFactory.createTitledBorder(
            BorderFactory.createLineBorder(Color.BLUE, 2), "Simulation Parameters",
            TitledBorder.LEFT, TitledBorder.TOP, new Font("Arial", Font.BOLD, 14), Color.BLUE));

        inputPanel.add(new JLabel("Waiting Area Capacity (1-10):"));
        waitingAreaField = new JTextField("5");
        inputPanel.add(waitingAreaField);

        inputPanel.add(new JLabel("Number of Pumps (1-8):"));
        pumpsField = new JTextField("3");
        inputPanel.add(pumpsField);

        inputPanel.add(new JLabel("Number of Cars:"));
        carsField = new JTextField("12");
        inputPanel.add(carsField);

        startButton = new JButton("Start Simulation");
        startButton.setBackground(new Color(50, 205, 50));
        startButton.setForeground(Color.WHITE);
        startButton.setFont(new Font("Arial", Font.BOLD, 14));
        inputPanel.add(new JLabel()); // Spacer
        inputPanel.add(startButton);

        //MIDDLE: Queue + Pumps
        toppanel = new JPanel(new GridLayout(1, 2, 15, 0));
        toppanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        // Waiting Queue Panel
        JPanel queuepanel = new JPanel(new BorderLayout());
        queuepanel.setBorder(BorderFactory.createTitledBorder(
            BorderFactory.createEtchedBorder(), "Waiting Queue",
            TitledBorder.CENTER, TitledBorder.TOP,
            new Font("Arial", Font.BOLD, 13), Color.DARK_GRAY));

        labelqueuecount = new JLabel("Cars waiting: 0 / 0", SwingConstants.CENTER);
        labelqueuecount.setFont(new Font("Arial", Font.BOLD, 14));
        queuepanel.add(labelqueuecount, BorderLayout.NORTH);

        panelwaiting = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 8));
        panelwaiting.setBackground(new Color(245, 245, 255));
        JScrollPane queueScroll = new JScrollPane(panelwaiting);
        queueScroll.setPreferredSize(new Dimension(380, 110));
        queuepanel.add(queueScroll, BorderLayout.CENTER);

        //Initial 3 Wash Bays
        JPanel pumppanel = createPumpsPanel(3);
        toppanel.add(queuepanel);
        toppanel.add(pumppanel);

        //STATUS BAR
        statusPanel = new JPanel();
        statusPanel.setBackground(new Color(0, 100, 0));
        statusPanel.setPreferredSize(new Dimension(950, 50));
        JLabel statusLabel = new JLabel("Ready to start simulation", SwingConstants.CENTER);
        statusLabel.setFont(new Font("Arial", Font.BOLD, 18));
        statusLabel.setForeground(Color.YELLOW);
        statusPanel.add(statusLabel);

        //ACTIVITY LOG
        JPanel logPanel = new JPanel(new BorderLayout());
        logPanel.setBorder(BorderFactory.createTitledBorder(
            BorderFactory.createEtchedBorder(), "Activity Log",
            TitledBorder.CENTER, TitledBorder.TOP,
            new Font("Arial", Font.BOLD, 13), Color.DARK_GRAY));

        texttimeline = new JTextArea(16, 50);
        texttimeline.setEditable(false);
        texttimeline.setFont(new Font("Consolas", Font.PLAIN, 12));
        texttimeline.setBackground(new Color(20, 20, 30));
        texttimeline.setForeground(Color.CYAN);
        logPanel.add(new JScrollPane(texttimeline), BorderLayout.CENTER);

        //LAYOUT: Combine All
        add(inputPanel, BorderLayout.NORTH);
        add(toppanel, BorderLayout.CENTER);

        // Use wrapper to stack status + log at bottom
        JPanel southWrapper = new JPanel(new BorderLayout());
        southWrapper.add(statusPanel, BorderLayout.NORTH);
        southWrapper.add(logPanel, BorderLayout.CENTER);
        add(southWrapper, BorderLayout.SOUTH);

        // Start button triggers simulation
        startButton.addActionListener(e -> startSimulationFromGUI());
    }
    // CREATE WASH BAYS (Permanent Blocks)
    private JPanel createPumpsPanel(int numpumps)
    {
        JPanel panel = new JPanel(new GridLayout(1, numpumps, 12, 0));
        panel.setBorder(BorderFactory.createTitledBorder(
            BorderFactory.createRaisedBevelBorder(), "Wash Stations",
            TitledBorder.CENTER, TitledBorder.TOP,
            new Font("Arial", Font.BOLD, 14), Color.BLUE));

        pumpLabels = new JLabel[numpumps];
        for (int i = 0; i < numpumps; i++) {
            pumpLabels[i] = new JLabel("Bay " + (i + 1) + ": Available", SwingConstants.CENTER);
            pumpLabels[i].setOpaque(true);
            pumpLabels[i].setBackground(new Color(230, 230, 250));
            pumpLabels[i].setForeground(Color.BLACK);
            pumpLabels[i].setFont(new Font("Arial", Font.BOLD, 13));
            pumpLabels[i].setBorder(BorderFactory.createLoweredBevelBorder());
            pumpLabels[i].setPreferredSize(new Dimension(130, 80));
            panel.add(pumpLabels[i]);
        }
        return panel;
    }
    // START SIMULATION - Called when button pressed
    private void startSimulationFromGUI() 
    {
        try {
            int queuecap = Integer.parseInt(waitingAreaField.getText());
            int numpumps = Integer.parseInt(pumpsField.getText());
            int numcars = Integer.parseInt(carsField.getText());

            // Input validation
            if (queuecap < 1 || queuecap > 10 || numpumps < 1 || numpumps > 8) {
                JOptionPane.showMessageDialog(this,
                    "Waiting Area: 1-10\nPumps: 1-8", "Invalid Input", JOptionPane.ERROR_MESSAGE);
                return;
            }

            // Reset everything
            this.queuecapacity = queuecap;
            this.numberofpumps = numpumps;
            this.waitingarea = new LinkedList<>();
            totalnumberofcars = numcars;

            // Update status bar
            statusPanel.removeAll();
            JLabel running = new JLabel("SIMULATION RUNNING...", SwingConstants.CENTER);
            running.setFont(new Font("Arial", Font.BOLD, 20));
            running.setForeground(Color.YELLOW);
            statusPanel.setBackground(new Color(139, 0, 0)); // Dark red
            statusPanel.add(running);
            statusPanel.revalidate();
            statusPanel.repaint();

            // Replace old pump panel with new one
            toppanel.remove(1);
            JPanel newPumps = createPumpsPanel(numpumps);
            toppanel.add(newPumps);
            toppanel.revalidate();

            // Reset UI
            updatequeuelabel(0, queuecap);
            texttimeline.setText("=== SIMULATION STARTED ===\n");

            // Initialize semaphores
            mutex = new Semaphore(1);           // Protects queue
            empty = new Semaphore(queuecap);    // Free slots in queue
            full = new Semaphore(0);            // Cars in queue
            pumpsemaphore = new Semaphore(numpumps); // Free pumps

            AtomicInteger processed = new AtomicInteger(0); // Track finished cars

            // Start pump threads (one per bay)
            for (int i = 0; i < numpumps; i++) {
                Pump pump = new Pump(i + 1, waitingarea, pumpsemaphore, mutex, empty, full,
                        processed, numcars, this);
                Thread t = new Thread(pump, "Pump-" + (i + 1));
                t.setDaemon(true);
                t.start();
            }

            // Start car threads (arrive one by one)
            for (int i = 1; i <= numcars; i++) {
                Car car = new Car(i, waitingarea, mutex, empty, full, this);
                Thread t = new Thread(car, "Car-" + i);
                t.setDaemon(true);
                t.start();
                Thread.sleep(600); // Stagger arrivals
            }

        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Please enter valid numbers!", "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    // SHOW FINAL COMPLETION MESSAGE
    public void showSimulationComplete() 
    {
        SwingUtilities.invokeLater(() -> {
            statusPanel.removeAll();
            JLabel done = new JLabel("ALL CARS PROCESSED — SIMULATION ENDS", SwingConstants.CENTER);
            done.setFont(new Font("Arial", Font.BOLD, 24));
            done.setForeground(Color.WHITE);
            statusPanel.setBackground(new Color(0, 128, 0)); // Green
            statusPanel.add(done);
            statusPanel.revalidate();
            statusPanel.repaint();

            texttimeline.append("\nALL CARS PROCESSED; SIMULATION ENDS\n");
        });
    }
    // UPDATE LOG (Thread-safe)
    public synchronized void updatetimeline(String message) 
    {
        SwingUtilities.invokeLater(() -> texttimeline.append(message + "\n"));
    }
    // UPDATE WAITING QUEUE VISUAL
    public synchronized void updatewaitingqueue()
    {
        SwingUtilities.invokeLater(() -> {
            panelwaiting.removeAll();
            for (Car c : waitingarea) {
                JButton btn = new JButton("C" + c.getCarId());
                btn.setBackground(new Color(255, 182, 193));
                btn.setForeground(Color.BLACK);
                btn.setFont(new Font("Arial", Font.BOLD, 12));
                btn.setPreferredSize(new Dimension(50, 50));
                panelwaiting.add(btn);
            }
            labelqueuecount.setText("Cars waiting: " + waitingarea.size() + " / " + queuecapacity);
            panelwaiting.revalidate();
            panelwaiting.repaint();
        });
    }
    // UPDATE QUEUE COUNTER LABEL
    public void updatequeuelabel(int current, int max) 
    {
        SwingUtilities.invokeLater(() -> labelqueuecount.setText("Cars waiting: " + current + " / " + max));
    }
    // UPDATE PUMP STATUS (Occupied / Free)
    public synchronized void updatepumpstatus(int index, String carname, boolean occupied)
    {
        SwingUtilities.invokeLater(() -> {
            if (index < pumpLabels.length) {
                if (occupied) {
                    pumpLabels[index].setText("Bay " + (index + 1) + ": C" + carname);
                    pumpLabels[index].setBackground(new Color(135, 206, 235));
                    pumpLabels[index].setForeground(Color.WHITE);
                } else {
                    pumpLabels[index].setText("Bay " + (index + 1) + ": Available");
                    pumpLabels[index].setBackground(new Color(230, 230, 250));
                    pumpLabels[index].setForeground(Color.BLACK);
                }
            }
        });
    }
}
// CUSTOM SEMAPHORE CLASS
class Semaphore 
{
    int value;               
    Queue<Thread> queue = new LinkedList<>(); 

    public Semaphore(int v) 
    { 
        value = v; 
    }

    // Wait for permit
    public synchronized void wait_semaphore() throws InterruptedException 
    {
        value--;
        if (value < 0)
        {
            queue.add(Thread.currentThread());
            wait(); // Block thread
        }
    }

    // Release permit
    public synchronized void notify_semaphore() 
    {
        value++;
        if (value <= 0) 
        {
            Thread t = queue.poll();
            if (t != null) notify(); // Wake one thread
        }
    }
}

// CAR THREAD - Arrives and joins queue
class Car implements Runnable 
{
    private final int car_id;
    private final Queue<Car> waitingQueue;
    private final Semaphore mutex, empty, full;
    private final CarWashGUI gui;

    public Car(int id, Queue<Car> q, Semaphore m, Semaphore e, Semaphore f, CarWashGUI g) 
    {
        this.car_id = id;
        this.waitingQueue = q;
        this.mutex = m;
        this.empty = e;
        this.full = f;
        this.gui = g;
    }

    public int getCarId() 
    { 
        return car_id;
    }

    @Override
    public void run()
    {
        try {
            gui.updatetimeline("C" + car_id + " arrived");

            empty.wait_semaphore();    // Wait for space in queue
            mutex.wait_semaphore();    // Enter critical section

            waitingQueue.add(this);
            gui.updatetimeline("C" + car_id + " is in queue and waiting"); // CLEAR MESSAGE
            gui.updatewaitingqueue();

            mutex.notify_semaphore();  // Leave critical section
            full.notify_semaphore();   // Signal: one more car in queue

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}

// PUMP THREAD - Washes one car at a time
class Pump implements Runnable 
{
    private final int pump_id;
    private final Queue<Car> queue;
    private final Semaphore pumps, mutex, empty, full;
    private final AtomicInteger processed;
    private final int totalCars;
    private final CarWashGUI gui;

    public Pump(int id, Queue<Car> q, Semaphore p, Semaphore m, Semaphore e, Semaphore f, AtomicInteger proc, int total, CarWashGUI g) 
    {
        this.pump_id = id;
        this.queue = q;
        this.pumps = p;
        this.mutex = m;
        this.empty = e;
        this.full = f;
        this.processed = proc;
        this.totalCars = total;
        this.gui = g;
    }

    @Override
    public void run() 
    {
        while (true) 
        {
            try 
            {
                full.wait_semaphore();     // Wait for a car in queue
                pumps.wait_semaphore();    // Wait for free bay

                mutex.wait_semaphore();
                Car car = queue.poll();    // Take car from queue
                mutex.notify_semaphore();

                if (car != null) 
                {
                    int cid = car.getCarId();

                    // Start washing
                    gui.updatetimeline("Pump " + pump_id + ": C" + cid + " begins service at Bay " + pump_id);
                    gui.updatepumpstatus(pump_id - 1, String.valueOf(cid), true);
                    gui.updatewaitingqueue();
                    empty.notify_semaphore();

                    // Simulate wash time
                    Thread.sleep(2000 + (long)(Math.random() * 3000));

                    // Finish
                    gui.updatetimeline("Pump " + pump_id + ": C" + cid + " finishes service");
                    gui.updatetimeline("Pump " + pump_id + ": Bay " + pump_id + " is now free");
                    gui.updatepumpstatus(pump_id - 1, String.valueOf(cid), false);

                    // Check if all done
                    if (processed.incrementAndGet() == totalCars) {
                        gui.showSimulationComplete(); // FINAL BANNER
                    }
                }
                pumps.notify_semaphore(); // Free the bay

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
    }
}