package model;


import model.Gender;


public abstract class Person {
    private String name;
    private int age;
    private Gender gender;

    public Person(String name, int age, Gender gender) {
        setName(name);
        setAge(age);
        setGender(gender);
    }

    
    
    public String getName() {
        return name;
    }

    public void setName(String name) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Name can't be empty.");
        }
        this.name = name.trim();
    }

    public int getAge() { return age; }

    public void setAge(int age) {
        if (age < 0) {
            throw new IllegalArgumentException("Age can't be negative.");
        }
        this.age = age;
    }

    public Gender getGender() { return gender; }

    public void setGender(Gender gender) {
        if (gender == null) {
            throw new IllegalArgumentException("Gender can't be null.");
        }
        this.gender = gender;
    }

    @Override
    public String toString() {
        return "Name: " + name + ", Age: " + age + ", Gender: " + gender;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (obj == null || getClass() != obj.getClass()) return false;
        Person other = (Person) obj;
        return name.equalsIgnoreCase(other.name)
                && age == other.age
                && gender == other.gender;
    }

}
