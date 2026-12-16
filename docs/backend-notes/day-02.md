### What is SpringBoot?

Springboot is a framework used for creating the skeleton of web application.Without springboot we need to do this task repeatedly like writing a code for server,then reading configurations and wiring code. 
In easy language springboot say i will manage these task you just focus on logic.

## Maven
Maven is a build tool,it is used for downloading libraries,compiles the code and packages it.
e.g: Consider you given a list to a shopkeeper regarding the products you required in this the shopkeeper will read the list and fetch the product from his store, this fetching work is done by maven.


## What is POM.xml ?
POM stands for Project Object Model,it is a configuration file used in Maven Projects in Java ,It contains information about your project such as :

+ Project Name
+ Project Version
+ Dependencies(external libraries)
+ Java Version
+ Plugins
+ Build Configuration


## For better understanding i am showing  pom.xml file
```<project xmlns="http://maven.apache.org/POM/4.0.0" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance" xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 https://maven.apache.org/xsd/maven-4.0.0.xsd">
<modelVersion>4.0.0</modelVersion>
<parent>
<groupId>org.springframework.boot</groupId>
<artifactId>spring-boot-starter-parent</artifactId>
<version>4.2.0</version>
<relativePath/>
<!--  lookup parent from repository  -->
</parent>
<groupId>com.gridweaver</groupId>
<artifactId>backend</artifactId>
<version>0.0.1-SNAPSHOT</version>
<name/>
<description/>
<url/>
<licenses>
<license/>
</licenses>
<developers>
<developer/>
</developers>
<scm>
<connection/>
<developerConnection/>
<tag/>
<url/>
</scm>
<properties>
<java.version>21</java.version>
</properties>
<dependencies>
<dependency>
<groupId>org.springframework.boot</groupId>
<artifactId>spring-boot-starter-webmvc</artifactId>
</dependency>
<dependency>
<groupId>org.springframework.boot</groupId>
<artifactId>spring-boot-starter-webmvc-test</artifactId>
<scope>test</scope>
</dependency>
</dependencies>
<build>
<plugins>
<plugin>
<groupId>org.springframework.boot</groupId>
<artifactId>spring-boot-maven-plugin</artifactId>
</plugin>
</plugins>
</build>
</project>
```

My project uses Java version 21 as its written in properties 

## Please Note !

+ If you downloaded jdk 17 in your machine  and you selected Java version as 21 in spring initializr then it may result to build failure problems 

+ 404 is HTTP Status code which represents client side error ,it means server is reachable , but it can't find the url or resource you want it means the url didnt exist.
