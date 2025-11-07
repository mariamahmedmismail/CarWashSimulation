import java.util.Scanner;
import java.util.Queue;
import java.util.LinkedList;
import java.util.ArrayList; 
import java.util.concurrent.atomic.AtomicInteger; 

public class ServiceStation
{
    public static void main(String [] args)
    {
        Scanner scanner = new Scanner(System.in);
        
        //Added validation loop for waiting area capacity
        int waiting_area_capacity;
        do {
            System.out.print("Enter Waiting Area Capacity (must be 1-10): ");
            waiting_area_capacity = scanner.nextInt();
            if (waiting_area_capacity < 1 || waiting_area_capacity > 10) {
                System.out.println("Error: Capacity must be between 1 and 10.");
            }
        } while (waiting_area_capacity < 1 || waiting_area_capacity > 10);

        System.out.print("Enter the number of pumps: ");
        int number_of_pumps = scanner.nextInt();

        // 1. Initialize shared resources
        Semaphore empty_slots = new Semaphore(waiting_area_capacity); // Tracks available waiting slots
        Semaphore filled_slots = new Semaphore(); // Tracks cars waiting for service (starts at 0)
        Semaphore pumps = new Semaphore(number_of_pumps); // Controls access to fuel pumps
        Semaphore mutex = new Semaphore(1); // Ensures mutual exclusion for queue access
        Queue<Car> queue_of_cars = new LinkedList<>(); // Shared queue for waiting cars

        System.out.print("Enter the number of cars that want to enter: ");
        int number_of_cars = scanner.nextInt();
         
        // Track how many cars have been processed
        AtomicInteger cars_processed_count = new AtomicInteger(0);
        // Signal when all cars are processed
        Semaphore doneSignal = new Semaphore(0);
        // Keep track of pump threads for cleanup
        ArrayList<Thread> pumpThreads = new ArrayList<>();

        System.out.println("\nStarting the simulation with " + number_of_pumps + 
                           " pumps and " + waiting_area_capacity + " waiting slots available");

        // 2. Create and start Car (Producer) threads
        for (int i = 0; i < number_of_cars; i++)
        {
            Car car_object = new Car(i + 1, queue_of_cars, mutex, empty_slots, filled_slots);
            Thread car_thread = new Thread(car_object, "Car " + (i + 1));
            car_thread.start();
            // Stagger car arrivals randomly
            try {
                Thread.sleep((long)(Math.random() * 1000));
            } catch (InterruptedException e) {}
        }

        // 3. Create and start Pump (Consumer) threads
        for (int i = 0; i < number_of_pumps; i++)
        {
            Pump pump_object = new Pump(i + 1, queue_of_cars, pumps, mutex, empty_slots, filled_slots,
                                        cars_processed_count, number_of_cars, doneSignal);
                                        
            Thread pump_thread = new Thread(pump_object, "Pump " + (i + 1));
            pump_thread.start();
            pumpThreads.add(pump_thread); // Store for later cleanup
        }

        // Wait until all cars are processed
        try {
            doneSignal.wait_semaphore();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        // Interrupt all pump threads to stop them
        for (Thread t : pumpThreads) {
            t.interrupt();
        }

        scanner.close();
    }
}

// ------------------ SEMAPHORE CLASS ------------------
class Semaphore
{
    public int value = 0;
    private final Queue<Thread> waiting_list = new LinkedList<>(); // Threads waiting for semaphore

    public Semaphore() { value = 0; }
    public Semaphore(int initial_value) { value = initial_value; }

    public synchronized void wait_semaphore() throws InterruptedException
    {
        value--;
        if (value < 0) // If no permits available, wait
        {
            waiting_list.add(Thread.currentThread());
            try {
                wait();
            } catch (InterruptedException e) {
                // Clean up if interrupted while waiting
                if (value < 0) {
                    waiting_list.remove(Thread.currentThread());
                }
                value++; // Restore the decrement
                throw e; // Re-throw the exception
            }
        }
    }

    public synchronized void notify_semaphore()
    {
        value++;
        if (value <= 0) // If threads are waiting, wake one
        {
            Thread waiting_thread = waiting_list.poll();
            if (waiting_thread != null)
                notify(); // Wake one waiting thread
        }
    }
}

// ------------------ CAR CLASS ------------------
class Car implements Runnable
{
    private int car_id;
    private Queue<Car> queue;
    private Semaphore mutex;
    private Semaphore empty_slots;
    private Semaphore full_slots;

    public Car(int id, Queue<Car> queue, Semaphore mutex, Semaphore empty_slots, Semaphore full_slots)
    {
        this.car_id = id;
        this.queue = queue;
        this.mutex = mutex;
        this.empty_slots = empty_slots;
        this.full_slots = full_slots;
    }

    public int getCarId() { return car_id; }

    @Override
    public void run()
    {
        try
        {
            System.out.println("C" + car_id + " arrived");

            empty_slots.wait_semaphore(); // Wait for an available waiting slot
            mutex.wait_semaphore(); // Get exclusive access to the queue

            queue.add(this); // Add car to the waiting queue
            System.out.println("C" + car_id + " arrived and waiting");

            mutex.notify_semaphore(); // Release queue access
            full_slots.notify_semaphore(); // Signal that a car is waiting
        }
        catch (InterruptedException e)
        {
            System.out.println("Car " + car_id + " was interrupted before entering queue.");
            Thread.currentThread().interrupt();
        }
    }
}

// ------------------ PUMP CLASS ------------------
class Pump implements Runnable
{
    private int pump_id;
    private Queue<Car> queue;
    private Semaphore mutex;
    private Semaphore empty_slots;
    private Semaphore full_slots;
    private Semaphore pumps; // Controls pump availability
    
    private AtomicInteger cars_processed_count;
    private int total_number_of_cars;
    private Semaphore doneSignal;
    
    public Pump(int id, Queue<Car> queue, Semaphore pumps, Semaphore mutex, Semaphore empty_slots, Semaphore full_slots,
                AtomicInteger cars_processed_count, int total_number_of_cars, Semaphore doneSignal)
    {
        this.pump_id = id;
        this.queue = queue;
        this.mutex = mutex;
        this.empty_slots = empty_slots;
        this.full_slots = full_slots;
        this.pumps = pumps;
        this.cars_processed_count = cars_processed_count;
        this.total_number_of_cars = total_number_of_cars;
        this.doneSignal = doneSignal;
    }

    @Override
    public void run()
    {
        while (true) 
        {
            try
            {
                full_slots.wait_semaphore(); // Wait for a car to be available
                pumps.wait_semaphore(); // Wait for a pump to be available

                // Check if thread was interrupted during waiting
                if (Thread.currentThread().isInterrupted()) {
                    pumps.notify_semaphore(); // Release the pump permit
                    break;
                }

                mutex.wait_semaphore(); // Get exclusive access to the queue
                Car car = queue.poll(); // Get next car from queue
                mutex.notify_semaphore(); // Release queue access
                
                empty_slots.notify_semaphore(); // Free up a waiting slot

                if (car != null)
                {
                    int carId = car.getCarId();

                    // Simulate serving the car
                    System.out.println("Pump " + pump_id + ": C" + carId + " Occupied");
                    System.out.println("Pump " + pump_id + ": C" + carId + " login");
                    System.out.println("Pump " + pump_id + ": C" + carId + " begins service at Bay " + pump_id);

                    // Simulate service time
                    Thread.sleep(2000 + (long)(Math.random() * 2000));

                    System.out.println("Pump " + pump_id + ": C" + carId + " finishes service");
                    System.out.println("Pump " + pump_id + ": Bay " + pump_id + " is now free");
                    
                    // Check if all cars have been processed
                    int count = cars_processed_count.incrementAndGet();
                    if (count == total_number_of_cars) {
                        System.out.println("\nAll cars processed; simulation ends");
                        doneSignal.notify_semaphore(); // Signal main thread that we're done
                    }
                }
                
                pumps.notify_semaphore(); // Release the pump for next car

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt(); // Restore interrupt status
                break; // Exit the loop
            }
        }
        System.out.println(Thread.currentThread().getName() + " shutting down.");
    }
}