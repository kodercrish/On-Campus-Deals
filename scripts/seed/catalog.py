"""What the sample marketplace sells.

One row per kind of item: title, category, price when new (rupees), what to search for when
looking for a photo, and one line of detail for the description.
"""

ITEMS = [
    # ---- BOOKS
    ("Engineering Physics textbook", "BOOKS", 650, "physics textbook", "Covers optics, lasers and quantum basics. Solved examples at the end of each chapter."),
    ("Data Structures and Algorithms book", "BOOKS", 780, "algorithms book", "Good for the DSA course and for placement prep. Every chapter has practice problems."),
    ("Organic Chemistry textbook", "BOOKS", 1200, "chemistry textbook", "Reaction mechanisms explained step by step. Sections 1 to 9 are highlighted."),
    ("Calculus problem book", "BOOKS", 550, "mathematics book", "Hundreds of problems with answers at the back. Good before the end-sem."),
    ("GATE preparation guide", "BOOKS", 900, "study guide book", "Previous year papers with solutions, topic wise. Latest edition."),
    ("Operating Systems concepts book", "BOOKS", 850, "operating systems book", "The dinosaur book. Clean copy, no torn pages."),
    ("Advanced Engineering Mathematics", "BOOKS", 1100, "engineering mathematics book", "Covers Fourier series, PDEs and complex analysis. Used for two semesters."),
    ("Novel paperback", "BOOKS", 299, "paperback novel", "A good read, finished it in a weekend. Pages are intact."),
    ("Let Us C programming book", "BOOKS", 480, "c programming book", "The classic first programming book. A few pencil notes in the margins."),
    ("Digital Electronics textbook", "BOOKS", 700, "digital electronics book", "Logic gates, flip-flops and counters. Has the lab experiments too."),
    ("Thermodynamics textbook", "BOOKS", 750, "thermodynamics book", "Steam tables included. Cover is slightly worn."),
    ("English grammar and composition", "BOOKS", 350, "english grammar book", "Useful for the communication skills course and for GRE prep."),

    # ---- ELECTRONICS
    ("Scientific calculator", "ELECTRONICS", 1100, "scientific calculator", "Casio fx-991 style, allowed in all exams. Fresh batteries."),
    ("Bluetooth headphones", "ELECTRONICS", 2500, "bluetooth headphones", "Over-ear, around 20 hours of battery. Comes with charging cable and pouch."),
    ("Laptop 8GB RAM", "ELECTRONICS", 22000, "laptop computer", "Core i5, 8GB RAM, 512GB SSD. Battery lasts about 4 hours. Charger included."),
    ("Desk lamp LED", "ELECTRONICS", 900, "desk lamp", "Three brightness levels and a flexible neck. Easy on the eyes for late night study."),
    ("Power bank 10000mAh", "ELECTRONICS", 1200, "power bank", "Charges a phone about three times. Two USB ports."),
    ("Raspberry Pi kit", "ELECTRONICS", 3600, "raspberry pi", "Board with case, power supply and a 32GB card. Good for IoT projects."),
    ("Monitor 24 inch", "ELECTRONICS", 6600, "computer monitor", "Full HD IPS panel, HDMI cable included. No dead pixels."),
    ("Smartphone", "ELECTRONICS", 15000, "smartphone", "6GB RAM, 128GB storage. Screen guard on since day one. Box and charger available."),
    ("Mechanical keyboard", "ELECTRONICS", 3000, "mechanical keyboard", "Blue switches, backlit, full size. Satisfying to type on."),
    ("Wireless mouse", "ELECTRONICS", 750, "computer mouse", "Silent clicks, USB receiver is attached. Works on all surfaces."),
    ("Arduino starter kit", "ELECTRONICS", 1800, "arduino", "Uno board with breadboard, sensors, LEDs and jumper wires. Everything is in the box."),
    ("Tablet 10 inch", "ELECTRONICS", 14000, "tablet computer", "Good for reading PDFs and taking notes. Cover and stylus included."),
    ("Portable Bluetooth speaker", "ELECTRONICS", 2200, "bluetooth speaker", "Loud and clear, splash proof. Battery lasts a full day."),
    ("Earphones with mic", "ELECTRONICS", 600, "earphones", "Wired, 3.5mm jack. Good bass and the mic works well on calls."),
    ("Webcam 1080p", "ELECTRONICS", 1800, "webcam", "Plug and play, built-in mic. Useful for online classes and interviews."),
    ("Table fan", "ELECTRONICS", 1800, "table fan", "Three speeds, oscillating. Quiet enough to sleep with."),

    # ---- FURNITURE
    ("Study table", "FURNITURE", 3750, "study desk", "Sturdy, with a drawer and a shelf. Easy to take apart for moving."),
    ("Plastic chair", "FURNITURE", 1000, "plastic chair", "Strong armless chair, easy to clean. Two available."),
    ("Bookshelf", "FURNITURE", 3000, "bookshelf", "Five shelves, holds a lot of books. Stable and does not wobble."),
    ("Single mattress", "FURNITURE", 3500, "mattress", "Foam, 4 inch. Clean, always used with a cover."),
    ("Folding bed", "FURNITURE", 2500, "folding bed", "Steel frame, folds flat. Good for guests or a small room."),
    ("Steel wardrobe", "FURNITURE", 6250, "steel wardrobe", "Two doors with a lock and a hanging rod. Pick up only, it is heavy."),
    ("Office chair", "FURNITURE", 4500, "office chair", "Adjustable height, cushioned back. The wheels roll smoothly."),
    ("Bean bag", "FURNITURE", 1800, "bean bag", "XL size, filled. Very comfortable for reading."),
    ("Shoe rack", "FURNITURE", 900, "shoe rack", "Four tiers, fits eight pairs. Light and easy to move."),
    ("Wall mirror", "FURNITURE", 700, "wall mirror", "Rectangular, comes with hooks for hanging."),

    # ---- CYCLES
    ("Hero Sprint cycle", "CYCLES", 5500, "bicycle", "Single speed, runs smooth. Seat is comfortable and the brakes are good."),
    ("Gear cycle 21 speed", "CYCLES", 9000, "geared bicycle", "21 gears, front suspension. Good for the campus and short trips outside."),
    ("Mountain bike", "CYCLES", 12000, "mountain bike", "Aluminium frame, disc brakes. Recently serviced."),
    ("Ladies cycle", "CYCLES", 4000, "ladies bicycle", "Step-through frame with a basket in front. Light and easy to ride."),
    ("Kids cycle", "CYCLES", 2500, "kids bicycle", "Small frame with training wheels. Suitable for ages 5 to 8."),
    ("Bicycle helmet", "CYCLES", 1200, "bicycle helmet", "Adjustable fit, ventilated. Not in any accident."),
    ("Cycle lock", "CYCLES", 500, "bicycle lock", "Thick cable lock with two keys."),
    ("Cycle pump", "CYCLES", 400, "bicycle pump", "Works on all valve types. Small enough to carry."),

    # ---- CLOTHING
    ("Hoodie", "CLOTHING", 1200, "hoodie", "Fleece lined, size M. Warm and soft, no pilling."),
    ("Jeans", "CLOTHING", 1650, "blue jeans", "Waist 32, slim fit. Colour has not faded."),
    ("Formal shirt", "CLOTHING", 1100, "formal shirt", "Size 40, light blue. Ironed and ready for interviews."),
    ("Sports jacket", "CLOTHING", 2250, "sports jacket", "Windproof and light, size L. Good for morning runs."),
    ("Lab coat", "CLOTHING", 500, "lab coat", "White cotton, size M. Washed and ironed."),
    ("Sneakers", "CLOTHING", 3000, "sneakers", "UK size 9, white. Comfortable for long walks."),
    ("Formal shoes", "CLOTHING", 2500, "formal leather shoes", "Black leather, UK size 8. Just polished."),
    ("Winter jacket", "CLOTHING", 3500, "winter jacket", "Thick and warm, size L. Zips and pockets all work."),
    ("T-shirt combo pack", "CLOTHING", 800, "t-shirt", "Pack of three cotton tees, size M. Plain colours."),
    ("Kurta", "CLOTHING", 900, "kurta", "Cotton, size 40. Worn for a couple of functions."),

    # ---- SPORTS
    ("Cricket bat", "SPORTS", 3000, "cricket bat", "English willow, full size. Knocked in and taped."),
    ("Badminton racket", "SPORTS", 1500, "badminton racket", "Lightweight with a cover. Strings are in good shape."),
    ("Football", "SPORTS", 900, "football ball", "Size 5, stitched. Holds air well."),
    ("Tennis racket", "SPORTS", 2400, "tennis racket", "Graphite frame with a cover. Grip was changed recently."),
    ("Gym dumbbells set", "SPORTS", 1500, "dumbbells", "Adjustable, up to 20 kg in total. Rods and plates included."),
    ("Yoga mat", "SPORTS", 700, "yoga mat", "6mm thick, non-slip. Comes with a carry strap."),
    ("Skipping rope", "SPORTS", 250, "skipping rope", "Adjustable length with ball bearings."),
    ("Basketball", "SPORTS", 1100, "basketball", "Size 7, good grip. Slightly worn from outdoor courts."),
    ("Table tennis bat set", "SPORTS", 800, "table tennis paddle", "Two bats and three balls in a case."),
    ("Chess set", "SPORTS", 600, "chess board", "Wooden board with weighted pieces. Folds into a box."),
    ("Carrom board", "SPORTS", 1500, "carrom board", "Full size with coins, striker and powder. A favourite in the hostel."),
    ("Shuttlecock tube", "SPORTS", 450, "badminton shuttlecock", "Tube of 12 feather shuttles, mostly unused."),

    # ---- STATIONERY
    ("Notebook pack", "STATIONERY", 400, "notebooks", "Five ruled notebooks, 200 pages each."),
    ("Geometry box", "STATIONERY", 300, "geometry set", "Compass, protractor, set squares and ruler. Complete."),
    ("Drafter", "STATIONERY", 900, "drafting tools", "Mini drafter for engineering graphics. Moves smoothly."),
    ("Fountain pen", "STATIONERY", 800, "fountain pen", "Smooth writer, with two ink cartridges."),
    ("Highlighter set", "STATIONERY", 250, "highlighter pens", "Six pastel colours, all of them still fresh."),
    ("Sketch pen set", "STATIONERY", 350, "colored markers", "24 colours, dual tip. Good for notes and posters."),
    ("A3 drawing board", "STATIONERY", 700, "drawing board", "Comes with a clip and a T-square. Good for graphics."),
    ("Stapler and punch", "STATIONERY", 250, "stapler", "Sturdy metal stapler and a two-hole punch."),
    ("Sticky notes pack", "STATIONERY", 150, "sticky notes", "Assorted colours, over 400 sheets."),
    ("Pen stand and organiser", "STATIONERY", 300, "desk organizer", "Keeps the desk tidy. Has slots for pens, phone and cards."),

    # ---- OTHER
    ("Bucket and mug set", "OTHER", 350, "plastic bucket", "20 litre bucket with a mug. Hostel essential."),
    ("Electric kettle", "OTHER", 1500, "electric kettle", "1.5 litre, auto shut-off. Great for tea and Maggi."),
    ("Extension board", "OTHER", 700, "power strip", "Four sockets with a 3 metre cable and a surge switch."),
    ("Backpack", "OTHER", 2000, "backpack", "30 litre with a laptop sleeve. Zips and straps are all strong."),
    ("Suitcase trolley", "OTHER", 4500, "suitcase", "Medium size, four wheels, TSA lock. Good for the trips home."),
    ("Steel water bottle", "OTHER", 500, "steel water bottle", "1 litre, keeps water cold for hours."),
    ("Induction cooktop", "OTHER", 2500, "induction cooktop", "Touch panel with preset modes. Works with any flat steel vessel."),
    ("Clothes iron", "OTHER", 1200, "clothes iron", "Steam iron, heats up quickly. No leaks."),
    ("Room heater", "OTHER", 2000, "room heater", "Two settings with a fan. Keeps a small room warm."),
    ("Padlock set", "OTHER", 300, "padlock", "Two padlocks with three keys each. Good for lockers."),
    ("Clothes hangers set", "OTHER", 250, "clothes hanger", "Pack of 12, sturdy plastic."),
    ("Lunch box", "OTHER", 500, "lunch box", "Three leakproof containers with a carry bag."),
]

# Every listing says how it ended up on sale, in a few different ways.
CONDITION_LINES = {
    "NEW": [
        "Brand new, never used.", "Still in the box, unopened.", "Bought last week, has the bill.",
        "Got a duplicate as a gift, so selling this one.",
    ],
    "LIKE_NEW": [
        "Used a couple of times, works perfectly.", "Barely used, looks like new.", "Used for one month only.",
        "Kept in its box most of the time.",
    ],
    "USED": [
        "Used for a year, some wear.", "Second hand but works fine.", "Used for two semesters.",
        "Has some scratches, nothing that affects use.",
    ],
}

CLOSING_LINES = [
    "Selling because I am graduating.", "Can pick up from the hostel.", "You can check it before buying.",
    "Price is slightly negotiable.", "Pay on pickup, cash or UPI after you have seen it.",
    "Message me here on the app if you are interested.", "Available for pickup after 6 pm.",
    "Moving out this month, so need to sell soon.", "Can meet near the library or the main gate.",
]

# Students who sell and buy. Each signs in as <name>@campus.dev with SEED_PASSWORD (the sample
# accounts all share it; change it with the SEED_PASSWORD environment variable before seeding).
SEED_PASSWORD = "campusdeals"
USERS = ["asha", "ben", "carol", "deepak", "esha", "farhan", "gauri", "harsh", "isha", "jay", "kiran", "leela",
         "manav", "nisha"]
