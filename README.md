Multi-threaded Service Station Simulation

This Java program simulates a busy service station (like a car wash or gas station) using multi-threading to manage concurrent car arrivals and servicing.

The simulation is a classic implementation of the Producer-Consumer Problem, where:

Producers: Car threads, which "produce" work by arriving at the station and entering a waiting queue.

Consumers: Pump threads, which "consume" the work by servicing the cars from the queue.

Bounded Buffer: A shared, fixed-size queue (queue_of_cars) that represents the station's waiting area.

Core Concepts Demonstrated

This project is a practical application of fundamental operating system and concurrency concepts:

Multi-threading: Uses Runnable to create concurrent Car and Pump threads.

Synchronization: Manages shared resources (the waiting queue) to prevent race conditions.

Semaphores: A custom Semaphore class is built from scratch to control access and flow:

empty_slots: A counting semaphore (initialized to waiting_area_capacity) that blocks cars when the waiting area is full.

full_slots: A counting semaphore (initialized to 0) that blocks pumps when the waiting area is empty.

pumps: A counting semaphore (initialized to number_of_pumps) that limits the number of cars being serviced simultaneously.

Mutual Exclusion (Mutex): A binary semaphore (mutex) is used to ensure that only one thread can access the queue_of_cars (to add or poll a car) at any given time, preventing data corruption.

Bounded Buffer: The combination of empty_slots, full_slots, and mutex correctly implements the bounded buffer pattern.

How It Works

The simulation is orchestrated by four classes:

1. ServiceStation (Main Class)

Prompts the user for three inputs:

Waiting Area Capacity: The number of cars that can wait (validated to be 1-10).

Number of Pumps: The number of cars that can be serviced at the same time.

Number of Cars: The total number of cars that will arrive for the simulation.

Initializes all shared resources: the queue and the four semaphores.

Creates and starts all Car and Pump threads.

Waits for a doneSignal from the last Pump thread before interrupting all pump threads to ensure a clean shutdown.

2. Semaphore Class

A custom implementation of a counting semaphore.

wait_semaphore(): Decrements the semaphore's value. If the value becomes negative, the calling thread is added to a waiting_list and put to sleep (wait()).

notify_semaphore(): Increments the semaphore's value. If the value is still zero or negative (meaning threads are waiting), it wakes up one waiting thread (notify()).

3. Car (Producer)

Each Car thread represents one car arriving at the station.

The run() method logic is:

Print C[id] arrived.

Wait for a free slot in the waiting area by calling empty_slots.wait_semaphore().

Acquire the lock for the queue: mutex.wait_semaphore().

Add itself to the queue_of_cars.

Print C[id] arrived and waiting.

Release the lock for the queue: mutex.notify_semaphore().

Signal to the pumps that a car is ready: full_slots.notify_semaphore().

4. Pump (Consumer)

Each Pump thread represents one service bay. It runs in an infinite while(true) loop.

The run() method logic is:

Wait for a car to be in the queue: full_slots.wait_semaphore().

Wait for a free pump: pumps.wait_semaphore().

Acquire the lock for the queue: mutex.wait_semaphore().

Get a car from the queue: queue.poll().

Release the lock for the queue: mutex.notify_semaphore().

Signal that a waiting slot is now free: empty_slots.notify_semaphore().

If a car was successfully retrieved:

Print service messages (Occupied, login, begins service...).

Simulate service time with Thread.sleep().

Print completion messages (finishes service, Bay... is now free).

Release the pump: pumps.notify_semaphore().

Atomically increment the processed car counter. If this is the last car, signal the main thread via doneSignal.notify_semaphore() that the simulation is complete.

The loop terminates when the main thread calls interrupt() on it after all cars are processed.

How to Run

The entire project is contained in a single Java file.

Save the Code:
Save the code as ServiceStation.java.

Compile:

javac ServiceStation.java


Run:

java ServiceStation


Follow the prompts:

Enter Waiting Area Capacity (must be 1-10): 5
Enter the number of pumps: 3
Enter the number of cars that want to enter: 5


Sample Output

Starting the simulation with 3 pumps and 5 waiting slots available

C1 arrived
C1 arrived and waiting
C2 arrived
C2 arrived and waiting
Pump 1: C1 Occupied
Pump 1: C1 login
Pump 1: C1 begins service at Bay 1
C3 arrived
C3 arrived and waiting
Pump 2: C2 Occupied
Pump 2: C2 login
Pump 2: C2 begins service at Bay 2
Pump 3: C3 Occupied
Pump 3: C3 login
Pump 3: C3 begins service at Bay 3
C4 arrived
C4 arrived and waiting
C5 arrived
C5 arrived and waiting
Pump 1: C1 finishes service
Pump 1: Bay 1 is now free
Pump 1: C4 Occupied
Pump 1: C4 login
Pump 1: C4 begins service at Bay 1
Pump 2: C2 finishes service
Pump 2: Bay 2 is now free
Pump 2: C5 Occupied
Pump 2: C5 login
Pump 2: C5 begins service at Bay 2
Pump 3: C3 finishes service
Pump 3: Bay 3 is now free
Pump 1: C4 finishes service
Pump 1: Bay 1 is now free
Pump 2: C5 finishes service
Pump 2: Bay 2 is now free

All cars processed; simulation ends
Pump 3 shutting down.
Pump 1 shutting down.
Pump 2 shutting down.
