## What is Kafka?
Kafka is a messaging system that helps different applications to communicate by sending,receiving and processing message.

## What is a Topic?
Topic is a folder where kafka messages are stored for e.g in  our gridweaver project for storing the battery data we can create a topic named as battery-event where we can store battery related data

## What is a partition, and why does Kafka divide a topic into partitions?
Partition can be termed as dividing the topics into smaller parts,consider a situation in our project gridweaver if at instance we get message from 10,000 batteries we cant handle them properly so for handling this issue we can use partition to efficently handle them.

## What is a Producer?
Producer is the sender.

In GridWeaver, imagine a battery device sending its information to Kafka. That device's application acts as a producer.

## What is a Consumer?
Consumer is the receiver.

It reads messages from Kafka and processes them.

For example, our backend can consume battery messages and update device information.

## What is a Consumer Group?
A consumer group is a group of consumers that work together to share the workload of processing messages.

For example, three consumers can process messages from three different partitions.

## What is offset?
Lets consider battery event topic has partition containing messages Offset 0 identifies the first message,Offset 1 identifies the second message,
Offset 2 identifies the third message. 
think of offset as a page number in a book ,
An offset helps a consumer track its reading position within a partition. Kafka stores the committed offset for the consumer group.

## Why do we key messages by deviceId?
We use deviceId as a key so that messages from the same battery device go to the same partition. This helps Kafka maintain the correct order of messages within that partition. It ensures our backend processes battery readings in the correct sequence

## Why commit offsets only after successful processing?
We should commit offsets only after successfully processing a message. If we commit before processing and our application crashes, the message might not be processed again. Committing after successful processing helps prevent message loss during normal consumer recovery