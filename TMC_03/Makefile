MVN ?= mvn

.PHONY: all build compile run test package clean

all: build

build: compile

compile:
	$(MVN) compile

run:
	$(MVN) exec:java

test:
	$(MVN) test

package:
	$(MVN) package

clean:
	$(MVN) clean
